# CastMember Aggregate (`admin-do-catalogo-gatoflix`)

*   **Author:** harolgyver
*   **Status:** Proposed
*   **Date:** 2026-11-28

--------------------------------------------------------------------------------

## Overview

O microsserviço `admin-do-catalogo-gatoflix` gerencia os metadados do catálogo de vídeos da plataforma GatoFlix. Atualmente, o catálogo suporta apenas `Category` e `Genre`. Este documento especifica a introdução do agregado `CastMember` (membro de elenco, classificado como `ACTOR` ou `DIRECTOR`) com ciclo de vida completo de administração (criação, consulta, listagem paginada, atualização e exclusão física) exposto via API REST/OpenAPI e persistido em MySQL.

## The Problem

Sem o agregado `CastMember`, administradores do catálogo não conseguem cadastrar, manter nem consultar atores e diretores de forma estruturada, o que bloqueia a modelagem futura do agregado `Video` (que referencia membros de elenco por identificador) e impede a busca paginada de elenco na interface administrativa.

Além disso, o repositório convive com dois estilos distintos de validação entre `Category` (validação externa com Vavr `Either`) e `Genre` (autovalidação no domínio com `NotificationException`), e o `GlobalExceptionHandler` atual não padroniza erros de desserialização JSON para campos enum no envelope `ApiError`. Implementar `CastMember` sem consolidar esses contratos introduziria respostas inconsistentes na API, testes de domínio não compiláveis ou intermitentes e retrabalho de gateway quando `Video` for adicionado.

## Goals

*   Permitir criar, consultar por ID, listar de forma paginada (com busca por `name` e ordenação controlada), atualizar e excluir fisicamente membros de elenco via `/cast_members`.
*   Garantir invariantes de domínio em construção e atualização de `CastMember` (`name` obrigatório com 3 a 255 caracteres após `trim`; `type` obrigatório entre `ACTOR` e `DIRECTOR`), sem corromper o estado em memória em caso de falha de validação.
*   Expor erros de entrada inválidos — incluindo valores desconhecidos de `type` e JSON malformado — de forma consistente no envelope `ApiError` com código HTTP adequado (`400` para desserialização/JSON inválido, `422` para regra de domínio, `404` para recurso ausente).
*   Versionar a tabela `cast_members` via Flyway (`V3`/`U3`) com armazenamento textual de `type` (`VARCHAR(32)`), mantendo compatibilidade entre H2 e MySQL.
*   Preparar o gateway com `existsByIds` para manter simetria com `CategoryGateway` e `GenreGateway` e suportar a futura validação de elenco pelo agregado `Video`.
*   Atingir cobertura determinística nos três módulos Gradle (`domain`, `application`, `infrastructure`), corrigindo e expandindo `CastMemberTest.java`, testes de casos de uso, gateway, controller, integração e E2E com Testcontainers.

## Non-Goals

*   Implementar soft-delete ou estado de ativação (`active` / `deletedAt`) em `CastMember`.
*   Adicionar filtro dedicado por `type` na listagem paginada nesta entrega (previsto apenas como evolução futura).
*   Criar ou alterar o agregado `Video` ou vínculos de tabelas relacionais com vídeos.
*   Introduzir autenticação, autorização, eventos de domínio ou mensageria (RabbitMQ/Kafka).
*   Refatorar retroativamente `Category` (Vavr `Either`) ou `Genre` para alterar código existente fora do escopo de `CastMember`.

## Open Questions

*   Nenhuma questão arquitetural em aberto. Todas as decisões de modelo, rota, tratamento de erro e testes foram resolvidas na etapa de brainstorm.

## Critical User Journeys (CUJs)

### CUJ 1: Cadastrar um novo membro de elenco

*   **Given**: O administrador do catálogo envia uma requisição `POST /cast_members` com JSON válido contendo `name` (entre 3 e 255 caracteres) e `type` (`ACTOR` ou `DIRECTOR`).
*   **When**: A API recebe o payload, executa o caso de uso de criação e persiste o registro no MySQL.
*   **Then**: O sistema retorna `201 Created` com header `Location: /cast_members/{id}`, corpo contendo o `id` gerado e registro salvo em `cast_members` com `created_at` igual a `updated_at`.

### CUJ 2: Rejeitar cadastro ou atualização com dados inválidos

*   **Given**: Um cliente envia `POST /cast_members` ou `PUT /cast_members/{id}` com `name` nulo, em branco, menor que 3 caracteres ou maior que 255 caracteres, `type` nulo, ou um valor de `type` inexistente no enum (ex.: `"PRODUCER"`).
*   **When**: A requisição passa pela desserialização JSON e/ou validação do agregado `CastMember`.
*   **Then**: Para violações de domínio (`name` inválido ou `type` nulo), a API retorna `422 Unprocessable Content` no envelope `ApiError` com todas as mensagens de erro acumuladas e sem alterar o estado do registro. Para `type` desconhecido ou JSON ilegível, o `GlobalExceptionHandler` retorna `400 Bad Request` no envelope `ApiError` (listando os valores aceitos `ACTOR, DIRECTOR` quando se tratar de enum inválido).

### CUJ 3: Consultar e listar membros de elenco com paginação

*   **Given**: Existem membros de elenco persistidos em `cast_members`.
*   **When**: O administrador chama `GET /cast_members/{id}` ou `GET /cast_members?search=...&page=...&perPage=...&sort=...&dir=...`.
*   **Then**: `GET /cast_members/{id}` retorna `200 OK` com `id`, `name`, `type`, `created_at` e `updated_at` (ou `404 Not Found` se ausente). `GET /cast_members` retorna `200 OK` com `Pagination<CastMemberListResponse>` (`id`, `name`, `type`, `created_at`) filtrando `search` apenas em `name` e ordenando apenas por campos permitidos.

### CUJ 4: Atualizar e excluir um membro de elenco

*   **Given**: Existe um `CastMember` persistido com `id` conhecido.
*   **When**: O administrador envia `PUT /cast_members/{id}` com novos `name` e `type` válidos e, posteriormente, `DELETE /cast_members/{id}`.
*   **Then**: O `PUT` retorna `200 OK` com o `id`, atualiza `name`, `type` e avança `updated_at` preservando `created_at`. O `DELETE` remove fisicamente o registro e retorna `204 No Content` de forma idempotente (inclusive se chamado novamente para um ID já removido).

## Technical Plan (Architecture)

O agregado `CastMember` segue estritamente a separação em três módulos Gradle do repositório (`domain` sem dependências de framework, `application` orquestrando casos de uso e `infrastructure` hospedando Spring Boot 4.2.0, JPA/Hibernate, Flyway e API REST).

### Fluxo de Dados e Fronteiras de Módulos

```mermaid
flowchart LR
    Client["HTTP Client / Swagger UI"] --> API["CastMemberAPI / CastMemberController\n(/cast_members)"]
    API -->|Invalid JSON / Enum| GEH["GlobalExceptionHandler\n(400 ApiError)"]
    API -->|Domain / NotFound| GEH2["GlobalExceptionHandler\n(422 / 404 ApiError)"]
    API --> UC["Application UseCases\n(Create, Update, Delete, GetById, List)"]
    UC --> DOM["Domain Aggregate\n(CastMember + CastMemberValidator)"]
    UC --> GW["CastMemberGateway (Interface)"]
    GW -. implementado por .-> MYSQL["CastMemberMySQLGateway"]
    MYSQL --> REPO["CastMemberRepository\n(JPA + Specification)"]
    REPO --> DB[("MySQL / H2\ncast_members")]
```

### 1. Módulo `domain`

*   **`CastMemberId`**: Estende `Identifier`. Fábricas `unique()` (UUID sem hifens em minúsculo, espelhando `GenreId`) e `from(String)` / `from(UUID)`.
*   **`CastMemberType`**: Enum com os valores `ACTOR` e `DIRECTOR`.
*   **`CastMember`**: Estende `AggregateRoot<CastMemberId>`.
    *   Campos: `id` (`CastMemberId`), `name` (`String`), `type` (`CastMemberType`), `createdAt` (`Instant`), `updatedAt` (`Instant`). Sem `active` nem `deletedAt`.
    *   Fábricas: `newMember(String aName, CastMemberType aType)` (gera `CastMemberId.unique()` e `now = InstantUtils.now()` para `createdAt` e `updatedAt`), `with(CastMemberId, String, CastMemberType, Instant, Instant)` e `with(CastMember)`.
    *   Validação na construção: o construtor chama `selfValidate()`, executando `CastMemberValidator` com `Notification.create()` e lançando `NotificationException("Failed to create a Aggregate CastMember", notification)` em caso de erro.
    *   **Atomicidade em `update(String aName, CastMemberType aType)`**: valida `(aName, aType)` **antes** de mutar `this.name`, `this.type` e `this.updatedAt`. Se houver erro, lança `NotificationException("Failed to update a Aggregate CastMember", notification)` preservando o estado anterior intacto em memória.
*   **`CastMemberValidator`**: Estende `Validator`.
    *   `checkNameConstraints()`: rejeita `null` (`"'name' should not be null"`), `isBlank()` (`"'name' should not be empty"`), e `name.trim().length() < 3 || > 255` (`"'name' must be between 3 and 255 characters"`).
    *   `checkTypeConstraints()`: rejeita `null` (`"'type' should not be null"`).
    *   Ambos os métodos executam na mesma passagem para acumular múltiplos erros simultâneos no `Notification`.
*   **`CastMemberGateway`**: Interface com `create(CastMember)`, `deleteById(CastMemberId)`, `findById(CastMemberId)`, `update(CastMember)`, `findAll(SearchQuery)` e `existsByIds(Iterable<CastMemberId>)`.

### 2. Módulo `application`

Segue o padrão de `Genre` (retorno direto de outputs, sem Vavr `Either`, lançando `NotificationException` ou `NotFoundException`):

*   **Create**: `CreateCastMemberCommand(name, type)` -> `CreateCastMemberUseCase` / `DefaultCreateCastMemberUseCase` -> `CreateCastMemberOutput(id)`.
*   **Update**: `UpdateCastMemberCommand(id, name, type)` -> `UpdateCastMemberUseCase` / `DefaultUpdateCastMemberUseCase` -> `UpdateCastMemberOutput(id)`. Busca por `CastMemberId.from(id)` (lança `NotFoundException` se ausente), chama `aMember.update(name, type)` e persiste via `gateway.update(...)`.
*   **Delete**: `DeleteCastMemberUseCase` (`UnitUseCase<String>`) / `DefaultDeleteCastMemberUseCase` -> `gateway.deleteById(CastMemberId.from(anId))`.
*   **GetById**: `GetCastMemberByIdUseCase` -> `CastMemberOutput(id, name, type, createdAt, updatedAt)`.
*   **List**: `ListCastMembersUseCase` -> `Pagination<CastMemberListOutput>` (`id, name, type, createdAt`).

### 3. Módulo `infrastructure`

*   **Persistência e Migrations (Flyway)**:
    *   `V3__Create_Cast_Member_Aggregate.sql`:
        ```sql
        CREATE TABLE cast_members (
            id VARCHAR(36) NOT NULL PRIMARY KEY,
            name VARCHAR(255) NOT NULL,
            type VARCHAR(32) NOT NULL,
            created_at DATETIME(6) NOT NULL,
            updated_at DATETIME(6) NOT NULL
        );
        ```
    *   `U3__Create_Cast_Member_Aggregate.sql`: `DROP TABLE IF EXISTS cast_members;`.
    *   `CastMemberJpaEntity`: `@Entity(name = "CastMember")`, `@Table(name = "cast_members")`, `@Enumerated(EnumType.STRING)` em `type`, `DATETIME(6)` em `created_at` e `updated_at`, com `from(CastMember)` e `toAggregate()`.
    *   `CastMemberRepository`: estende `JpaRepository<CastMemberJpaEntity, String>` e `JpaSpecificationExecutor<CastMemberJpaEntity>`, com `@Query("select cm.id from CastMember cm where cm.id in :ids") List<String> existsByIds(@Param("ids") List<String> ids)`.
    *   `CastMemberMySQLGateway`: allowlist de ordenação `Set.of("id", "name", "type", "createdAt", "updatedAt")` (padrão `"name"`), filtro `terms` apenas em `"name"` via `SpecificationUtils.like("name", terms.trim())`, `deleteById` idempotente (verifica `existsById` antes de remover) e `existsByIds` tratando iterável vazio sem consulta SQL.
*   **API REST e OpenAPI**:
    *   `CastMemberAPI`: `@RequestMapping(value = "cast_members")` e `@Tag(name = "Cast Members")`, expondo `POST /cast_members` (`201`), `GET /cast_members` (`200`), `GET /cast_members/{id}` (`200`/`404`), `PUT /cast_members/{id}` (`200`/`404`/`422`) e `DELETE /cast_members/{id}` (`204`).
    *   DTOs (com `@JsonProperty` de `com.fasterxml.jackson.annotation.JsonProperty`):
        *   `CreateCastMemberRequest(String name, CastMemberType type)`
        *   `UpdateCastMemberRequest(String name, CastMemberType type)`
        *   `CastMemberResponse(id, name, type, created_at, updated_at)`
        *   `CastMemberListResponse(id, name, type, created_at)`
    *   `CastMemberApiPresenter` e `CastMemberController` (retornando `Location: /cast_members/{id}` no `POST`).
    *   `CastMemberUseCaseConfig`: registra os 5 beans de caso de uso injetando `CastMemberGateway`.
*   **Tratamento de Erro em `GlobalExceptionHandler`**:
    *   Adicionar `@ExceptionHandler(HttpMessageNotReadableException.class)` retornando `400 Bad Request` no envelope `ApiError(String message, List<Error> errors)`.
    *   Inspecionar a cadeia de causas para `tools.jackson.databind.exc.InvalidFormatException` (Jackson 3 do Spring Boot 4.2.0): se `targetType != null && targetType.isEnum()`, formatar mensagem indicando o campo e os valores aceitos (`Arrays.stream(targetType.getEnumConstants()).map(Object::toString).collect(Collectors.joining(", "))`).
    *   Para JSON malformado ou demais falhas de leitura, retornar mensagem genérica no mesmo envelope `ApiError` sem expor stacktrace ou nomes de classes internas do Jackson.

--------------------------------------------------------------------------------

## Non-Functional Requirements

*   **Segurança e Proteção de Bordas**: O handler de `HttpMessageNotReadableException` não deve vazar detalhes internos de desserialização (nomes de classes Java, linhas internas do parser Jackson). A ordenação em `CastMemberMySQLGateway` usa allowlist fixa para impedir exceções ou abuso de campos inexistentes em `Sort.by(...)`.
*   **Compatibilidade e Rollback**: `V3__Create_Cast_Member_Aggregate.sql` é puramente aditiva (zero impacto nas tabelas `categories` e `genres`). O rollback documentado está em `U3__Create_Cast_Member_Aggregate.sql`. O uso de `VARCHAR(32)` para `type` evita quebra de compatibilidade caso novos valores sejam adicionados ao enum no futuro.
*   **Determinismo de Testes**: `CastMemberTest` deve evitar dependência de avanço acidental de relógio em microssegundos ao validar `updatedAt` (usando `CastMember.with(...)` com `Instant` anterior fixo ou abstração de `Clock`), garantindo builds estáveis em CI.

## Alternatives Considered

### Alternative A: Seguir o padrão legado de `Category` (validação externa + Vavr `Either` + `Cloneable`)

*   **Pros**: Mantém paridade com o primeiro agregado criado no repositório (`Category`) e evita lançamento de exceções em fluxos de validação.
*   **Cons**: Introduz boilerplate de `Either<Notification, Output>` em todos os casos de uso e controllers, permite instanciar agregados em estado inválido se `validate()` for esquecido e diverge do padrão mais recente adotado em `Genre`.
*   **Reason for Rejection**: Rejected by author: o padrão `Genre` (autovalidação via `selfValidate()` + `NotificationException`) já é o padrão técnico vigente do projeto e garante invariantes na própria borda do agregado.

### Alternative B: Receber `type` como `String` nos DTOs de request e converter no UseCase

*   **Pros**: Permite que valores inválidos de `type` caiam no `Notification` do domínio e retornem `422` sem alterar `GlobalExceptionHandler`.
*   **Cons**: Perde a tipagem forte na borda HTTP, degrada a documentação automática de enum no OpenAPI/Swagger, espalha lógica de parsing de string para enum pelos casos de uso e não protege outros endpoints contra JSON malformado.
*   **Reason for Rejection**: Rejected by author: manter `CastMemberType` nos DTOs preserva o contrato OpenAPI tipado e tratar `HttpMessageNotReadableException` no `GlobalExceptionHandler` padroniza respostas `400` no envelope `ApiError` para toda a aplicação.

### Alternative C: Incluir soft-delete (`active` e `deletedAt`) em `CastMember`

*   **Pros**: Simetria de colunas com `categories` e `genres` e possibilidade de reativação futura.
*   **Cons**: Adiciona campos, regras de transição (`activate`/`deactivate`) e complexidade de consulta não exigidos pelo domínio de membros de elenco.
*   **Reason for Rejection**: Rejected by author: o modelo de negócio de `CastMember` possui apenas `createdAt` e `updatedAt`, com exclusão física idempotente.

### Alternative D: Persistir `type` como `TINYINT` (ordinal do enum) no MySQL

*   **Pros**: Ocupa menos bytes por linha na tabela `cast_members`.
*   **Cons**: Qualquer reordenação no enum `CastMemberType` corrompe silenciosamente registros existentes, dificulta inspeção direta via SQL/BI e impede ordenação alfabética previsível.
*   **Reason for Rejection**: Rejected by author: `VARCHAR(32) NOT NULL` com `@Enumerated(EnumType.STRING)` elimina risco de corrupção por reordenação e garante portabilidade entre H2 e MySQL.

### Alternative E: Adiar `CastMemberGateway.existsByIds` para a implementação do agregado `Video`

*   **Pros**: Evita adicionar um método de gateway ainda sem consumidor direto em `application`.
*   **Cons**: Quebra a simetria com `CategoryGateway` e `GenreGateway` e exige alteração futura na interface e implementação do gateway ao construir `Video`.
*   **Reason for Rejection**: Rejected by author: o custo imediato é mínimo (uma assinatura, uma query JPQL e testes no gateway) e prepara a validação de elenco para `Video`.

### Alternative F: Criar `UnitTest` em `domain/src/test` para satisfazer `CastMemberTest`

*   **Pros**: Evita alterar a linha de declaração da classe `CastMemberTest` existente.
*   **Cons**: Cria uma classe base sem comportamento real e divergente de `GenreTest` (que não usa superclasse).
*   **Reason for Rejection**: Rejected by author: remover `extends UnitTest` mantém `CastMemberTest` alinhado a `GenreTest`.

### Alternative G: Incluir `updated_at` em `CastMemberListResponse` e filtrar `type` via `terms`

*   **Pros**: Expõe timestamp de atualização na listagem e permite tentar buscar por `"ACTOR"` ou `"DIRECTOR"` no campo livre `search`.
*   **Cons**: Quebra a paridade de payload com `GenreListResponse` (`id, name, ..., created_at`), gera ambiguidade semântica em `terms` e impede uso direto de `SpecificationUtils.like` sobre enum JPA.
*   **Reason for Rejection**: Rejected by author: manter `CastMemberListResponse(id, name, type, created_at)` espelhando `GenreListResponse` e limitar `terms` à busca em `name`.

--------------------------------------------------------------------------------

### Future Improvements

*   **Filtro dedicado por `type` na listagem**: Adicionar parâmetro de query opcional (ex.: `type=ACTOR`) em `GET /cast_members` e no `SearchQuery` quando houver demanda do frontend administrativo, sem sobrecarregar `terms`.
*   **Integração com o agregado `Video`**: Consumir `CastMemberGateway.existsByIds` na criação e atualização de vídeos para validar referências de elenco de forma análoga a `GenreCategoriesValidator`.

--------------------------------------------------------------------------------

## Detailed Implementation Plan

Todos os caminhos abaixo são relativos à raiz do projeto `admin-do-catalogo-gatoflix/`. Nenhum arquivo existente de `Category` ou `Genre` será alterado fora do estritamente necessário (`GlobalExceptionHandler`, `MySQLCleanUpExtension`, `MockDsl` e `README.md`).

### Target Files to Create/Modify

#### Módulo `domain` (Produção e Testes)

1.  `domain/src/main/java/com/fullcycle/admin/catalogo/domain/castmember/CastMemberId.java` (**Create**)
    *   **Type / Scope**: Domain Value Object / Identifier.
    *   **Proposed Changes**: Estender `Identifier`. Implementar `unique()`, `from(String)` e `from(UUID)`, com `equals`/`hashCode` baseados em `value`, seguindo exatamente `GenreId`.
2.  `domain/src/main/java/com/fullcycle/admin/catalogo/domain/castmember/CastMemberType.java` (**Create**)
    *   **Type / Scope**: Domain Enum.
    *   **Proposed Changes**: Definir enum com constantes `ACTOR` e `DIRECTOR`.
3.  `domain/src/main/java/com/fullcycle/admin/catalogo/domain/castmember/CastMemberValidator.java` (**Create**)
    *   **Type / Scope**: Domain Validator.
    *   **Proposed Changes**: Estender `Validator` com `NAME_MIN_LENGTH = 3` e `NAME_MAX_LENGTH = 255`. Executar `checkNameConstraints()` (`null`, `isBlank()`, `trim().length() < 3 || > 255`) e `checkTypeConstraints()` (`null`) na mesma passagem para acumular múltiplos erros no `ValidationHandler`.
4.  `domain/src/main/java/com/fullcycle/admin/catalogo/domain/castmember/CastMember.java` (**Create**)
    *   **Type / Scope**: Domain AggregateRoot.
    *   **Proposed Changes**: Estender `AggregateRoot<CastMemberId>` com `name`, `type`, `createdAt`, `updatedAt`. Expor `newMember(name, type)`, `with(id, name, type, createdAt, updatedAt)`, `with(CastMember)` e `update(name, type)`. Chamar `selfValidate()` no construtor (lançando `NotificationException`). Em `update(name, type)`, validar os valores candidatos `(aName, aType)` **antes** de mutar `this.name`, `this.type` e `this.updatedAt`.
5.  `domain/src/main/java/com/fullcycle/admin/catalogo/domain/castmember/CastMemberGateway.java` (**Create**)
    *   **Type / Scope**: Domain Gateway Interface.
    *   **Proposed Changes**: Declarar `create(CastMember)`, `deleteById(CastMemberId)`, `findById(CastMemberId)`, `update(CastMember)`, `findAll(SearchQuery)` e `existsByIds(Iterable<CastMemberId>)`.
6.  `domain/src/test/java/com/fullcycle/admin/catalogo/domain/castmember/CastMemberTest.java` (**Modify**)
    *   **Type / Scope**: Domain Unit Test.
    *   **Proposed Changes**: Remover `extends UnitTest` (alinhando a `GenreTest`), adicionar todos os imports necessários, incluir `@ParameterizedTest` com `@ValueSource(strings = {"a", "ab", " a "})` e fronteira de 3 caracteres (`newMember` e `update`), incluir teste de múltiplos erros (`name = null` e `type = null` -> `errorCount == 2`), incluir testes de `with(...)` e validar que `update()` inválido não altera estado em memória. Eliminar flakiness da asserção de `updatedAt` construindo o membro inicial com `CastMember.with(...)` usando `Instant` anterior fixo (ou `Clock`).

#### Módulo `application` (Produção e Testes)

7.  `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/create/CreateCastMemberCommand.java` (**Create**)
    *   **Type / Scope**: Application Command Record.
    *   **Proposed Changes**: Record `(String name, CastMemberType type)` com fábrica `with(String, CastMemberType)`.
8.  `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/create/CreateCastMemberOutput.java` (**Create**)
    *   **Type / Scope**: Application Output Record.
    *   **Proposed Changes**: Record `(String id)` com fábricas `from(CastMemberId)` e `from(CastMember)`.
9.  `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/create/CreateCastMemberUseCase.java` (**Create**)
    *   **Type / Scope**: Application Abstract UseCase.
    *   **Proposed Changes**: Estender `UseCase<CreateCastMemberCommand, CreateCastMemberOutput>`.
10. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/create/DefaultCreateCastMemberUseCase.java` (**Create**)
    *   **Type / Scope**: Application UseCase Implementation.
    *   **Proposed Changes**: Instanciar `CastMember.newMember(name, type)` (capturando validação via `Notification` / lançando `NotificationException` com mensagem padronizada) e persistir via `castMemberGateway.create(...)`.
11. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/update/UpdateCastMemberCommand.java` (**Create**)
    *   **Type / Scope**: Application Command Record.
    *   **Proposed Changes**: Record `(String id, String name, CastMemberType type)` com fábrica `with(String, String, CastMemberType)`.
12. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/update/UpdateCastMemberOutput.java` (**Create**)
    *   **Type / Scope**: Application Output Record.
    *   **Proposed Changes**: Record `(String id)` com fábricas `from(CastMemberId)` e `from(CastMember)`.
13. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/update/UpdateCastMemberUseCase.java` (**Create**)
    *   **Type / Scope**: Application Abstract UseCase.
    *   **Proposed Changes**: Estender `UseCase<UpdateCastMemberCommand, UpdateCastMemberOutput>`.
14. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/update/DefaultUpdateCastMemberUseCase.java` (**Create**)
    *   **Type / Scope**: Application UseCase Implementation.
    *   **Proposed Changes**: Buscar via `castMemberGateway.findById(CastMemberId.from(id))` (lançando `NotFoundException.with(CastMember.class, anId)` se ausente), executar `aMember.update(name, type)` dentro de `notification.validate(...)` (lançando `NotificationException` se inválido) e persistir via `castMemberGateway.update(...)`.
15. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/delete/DeleteCastMemberUseCase.java` (**Create**)
    *   **Type / Scope**: Application Abstract UseCase.
    *   **Proposed Changes**: Estender `UnitUseCase<String>`.
16. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/delete/DefaultDeleteCastMemberUseCase.java` (**Create**)
    *   **Type / Scope**: Application UseCase Implementation.
    *   **Proposed Changes**: Delegar `castMemberGateway.deleteById(CastMemberId.from(anId))`.
17. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/get/CastMemberOutput.java` (**Create**)
    *   **Type / Scope**: Application Output Record.
    *   **Proposed Changes**: Record `(String id, String name, CastMemberType type, Instant createdAt, Instant updatedAt)` com fábrica `from(CastMember)`.
18. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/get/GetCastMemberByIdUseCase.java` (**Create**)
    *   **Type / Scope**: Application Abstract UseCase.
    *   **Proposed Changes**: Estender `UseCase<String, CastMemberOutput>`.
19. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/get/DefaultGetCastMemberByIdUseCase.java` (**Create**)
    *   **Type / Scope**: Application UseCase Implementation.
    *   **Proposed Changes**: Buscar no gateway e mapear via `CastMemberOutput::from` ou lançar `NotFoundException.with(CastMember.class, anId)`.
20. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/list/CastMemberListOutput.java` (**Create**)
    *   **Type / Scope**: Application Output Record.
    *   **Proposed Changes**: Record `(String id, String name, CastMemberType type, Instant createdAt)` com fábrica `from(CastMember)`.
21. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/list/ListCastMembersUseCase.java` (**Create**)
    *   **Type / Scope**: Application Abstract UseCase.
    *   **Proposed Changes**: Estender `UseCase<SearchQuery, Pagination<CastMemberListOutput>>`.
22. `application/src/main/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/list/DefaultListCastMembersUseCase.java` (**Create**)
    *   **Type / Scope**: Application UseCase Implementation.
    *   **Proposed Changes**: Delegar `castMemberGateway.findAll(aQuery).map(CastMemberListOutput::from)`.
23. `application/src/test/java/com/fullcycle/admin/catalogo/application/castmember/create/CreateCastMemberUseCaseTest.java` (**Create**)
    *   **Type / Scope**: Application Unit Test (Mockito, `extends UseCaseTest`).
    *   **Proposed Changes**: Cobrir criação válida, `name` inválido (`null`, vazio, `< 3`, `> 255`) e `type` nulo garantindo que o gateway não é chamado em erro.
24. `application/src/test/java/com/fullcycle/admin/catalogo/application/castmember/update/UpdateCastMemberUseCaseTest.java` (**Create**)
    *   **Type / Scope**: Application Unit Test.
    *   **Proposed Changes**: Cobrir atualização válida, parâmetros inválidos (`NotificationException` sem chamar `gateway.update`) e ID inexistente (`NotFoundException`).
25. `application/src/test/java/com/fullcycle/admin/catalogo/application/castmember/delete/DeleteCastMemberUseCaseTest.java` (**Create**)
    *   **Type / Scope**: Application Unit Test.
    *   **Proposed Changes**: Cobrir deleção válida e propagação de exceção inesperada do gateway.
26. `application/src/test/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/get/GetCastMemberByIdUseCaseTest.java` (**Create**)
    *   **Type / Scope**: Application Unit Test.
    *   **Proposed Changes**: Cobrir busca por ID existente e `NotFoundException` para ID inexistente.
27. `application/src/test/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/list/ListCastMembersUseCaseTest.java` (**Create**)
    *   **Type / Scope**: Application Unit Test.
    *   **Proposed Changes**: Cobrir listagem com resultados, lista vazia e erro do gateway.

#### Módulo `infrastructure` (Migrations, Persistência, API e Configuração)

28. `infrastructure/src/main/resources/db/migration/V3__Create_Cast_Member_Aggregate.sql` (**Create**)
    *   **Type / Scope**: Flyway Migration.
    *   **Proposed Changes**: Criar tabela `cast_members` (`id VARCHAR(36) PRIMARY KEY`, `name VARCHAR(255) NOT NULL`, `type VARCHAR(32) NOT NULL`, `created_at DATETIME(6) NOT NULL`, `updated_at DATETIME(6) NOT NULL`).
29. `infrastructure/src/main/resources/db/migration/U3__Create_Cast_Member_Aggregate.sql` (**Create**)
    *   **Type / Scope**: Flyway Undo Migration.
    *   **Proposed Changes**: `DROP TABLE IF EXISTS cast_members;`, espelhando `U1` e `U2`.
30. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/castmember/persistence/CastMemberJpaEntity.java` (**Create**)
    *   **Type / Scope**: JPA Entity.
    *   **Proposed Changes**: Mapear `@Entity(name = "CastMember")` / `@Table(name = "cast_members")` com `@Enumerated(EnumType.STRING)` em `type` e `DATETIME(6)` em `created_at` e `updated_at`, além de `from(CastMember)` e `toAggregate()`.
31. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/castmember/persistence/CastMemberRepository.java` (**Create**)
    *   **Type / Scope**: Spring Data JPA Repository.
    *   **Proposed Changes**: Estender `JpaRepository<CastMemberJpaEntity, String>` e `JpaSpecificationExecutor<CastMemberJpaEntity>`, com `@Query` `existsByIds(@Param("ids") List<String> ids)`.
32. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/castmember/CastMemberMySQLGateway.java` (**Create**)
    *   **Type / Scope**: Infrastructure Gateway Component.
    *   **Proposed Changes**: Implementar `CastMemberGateway` espelhando `GenreMySQLGateway` (allowlist de sort `id`, `name`, `type`, `createdAt`, `updatedAt`, padrão `name`; filtro `terms` em `name`; `deleteById` idempotente; `existsByIds` tratando lista vazia).
33. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/castmember/models/CreateCastMemberRequest.java` (**Create**)
    *   **Type / Scope**: HTTP Request DTO Record.
    *   **Proposed Changes**: Record `(@JsonProperty("name") String name, @JsonProperty("type") CastMemberType type)`.
34. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/castmember/models/UpdateCastMemberRequest.java` (**Create**)
    *   **Type / Scope**: HTTP Request DTO Record.
    *   **Proposed Changes**: Record `(@JsonProperty("name") String name, @JsonProperty("type") CastMemberType type)`.
35. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/castmember/models/CastMemberResponse.java` (**Create**)
    *   **Type / Scope**: HTTP Response DTO Record.
    *   **Proposed Changes**: Record com `@JsonProperty` para `id`, `name`, `type`, `created_at` e `updated_at`.
36. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/castmember/models/CastMemberListResponse.java` (**Create**)
    *   **Type / Scope**: HTTP Response DTO Record.
    *   **Proposed Changes**: Record com `@JsonProperty` para `id`, `name`, `type` e `created_at`.
37. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/castmember/presenters/CastMemberApiPresenter.java` (**Create**)
    *   **Type / Scope**: API Presenter Interface.
    *   **Proposed Changes**: Métodos estáticos `present(CastMemberOutput)` -> `CastMemberResponse` e `present(CastMemberListOutput)` -> `CastMemberListResponse`.
38. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/api/CastMemberAPI.java` (**Create**)
    *   **Type / Scope**: REST API Interface + OpenAPI Annotations.
    *   **Proposed Changes**: `@RequestMapping("cast_members")` e `@Tag(name = "Cast Members")` com operações `POST`, `GET` (paginado), `GET /{id}`, `PUT /{id}` e `DELETE /{id}` (`204 No Content`).
39. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/api/controllers/CastMemberController.java` (**Create**)
    *   **Type / Scope**: Spring `@RestController`.
    *   **Proposed Changes**: Implementar `CastMemberAPI` delegando aos 5 casos de uso, retornando `Location: /cast_members/{id}` no `POST`.
40. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/configuration/usecases/CastMemberUseCaseConfig.java` (**Create**)
    *   **Type / Scope**: Spring `@Configuration`.
    *   **Proposed Changes**: Registrar os 5 beans de caso de uso de `CastMember` recebendo `CastMemberGateway`.
41. `infrastructure/src/main/java/com/fullcycle/admin/catalogo/infrastructure/api/controllers/GlobalExceptionHandler.java` (**Modify**)
    *   **Type / Scope**: Global REST Exception Handler.
    *   **Proposed Changes**: Adicionar `@ExceptionHandler(HttpMessageNotReadableException.class)` retornando `400 Bad Request` no envelope `ApiError`. Quando a causa for `tools.jackson.databind.exc.InvalidFormatException` para um tipo enum, informar o campo e os valores aceitos (`getEnumConstants()`); nos demais casos de corpo ilegível/JSON malformado, retornar mensagem genérica sem vazar internos do Jackson.

#### Módulo `infrastructure` (Testes de Slice, Integração, E2E e Documentação)

42. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/MySQLCleanUpExtension.java` (**Modify**)
    *   **Type / Scope**: JUnit 5 Test Extension.
    *   **Proposed Changes**: Incluir `appContext.getBean(CastMemberRepository.class)` na lista de repositórios limpos antes de cada teste.
43. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/e2e/MockDsl.java` (**Modify**)
    *   **Type / Scope**: E2E Test DSL.
    *   **Proposed Changes**: Adicionar helpers `givenACastMember`, `givenACastMemberResult`, `listCastMembers`, `retrieveACastMember`, `retrieveACastMemberResult`, `updateACastMember` e `deleteACastMember` apontando para `/cast_members`.
44. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/infrastructure/castmember/CastMemberMySQLGatewayTest.java` (**Create**)
    *   **Type / Scope**: `@MySQLGatewayTest` (H2 em modo MySQL).
    *   **Proposed Changes**: Cobrir `create`, `update`, `deleteById` (existente e inexistente), `findById` (existente e inexistente), `findAll` (paginação, `terms` por `name`, ordenação válida e fallback de sort inválido) e `existsByIds` (IDs existentes, mistos e lista vazia).
45. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/infrastructure/api/CastMemberAPITest.java` (**Create**)
    *   **Type / Scope**: `@ControllerTest` (MockMvc).
    *   **Proposed Changes**: Cobrir todos os endpoints (`POST`, `GET`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`), erros `404` e `422`, e explicitamente os cenários de `400 Bad Request` no envelope `ApiError` para `"type": "INVALID"` (validando menção a `ACTOR, DIRECTOR`) e JSON malformado.
46. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/infrastructure/castmember/models/CreateCastMemberRequestTest.java` (**Create**)
    *   **Type / Scope**: `@JacksonTest`.
    *   **Proposed Changes**: Verificar desserialização e serialização de `CreateCastMemberRequest`.
47. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/infrastructure/castmember/models/UpdateCastMemberRequestTest.java` (**Create**)
    *   **Type / Scope**: `@JacksonTest`.
    *   **Proposed Changes**: Verificar desserialização e serialização de `UpdateCastMemberRequest`.
48. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/infrastructure/castmember/models/CastMemberResponseTest.java` (**Create**)
    *   **Type / Scope**: `@JacksonTest`.
    *   **Proposed Changes**: Verificar serialização snake_case (`created_at`, `updated_at`) de `CastMemberResponse`.
49. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/infrastructure/castmember/models/CastMemberListResponseTest.java` (**Create**)
    *   **Type / Scope**: `@JacksonTest`.
    *   **Proposed Changes**: Verificar serialização (`id`, `name`, `type`, `created_at`) de `CastMemberListResponse`.
50. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/application/castmember/create/CreateCastMemberUseCaseIT.java` (**Create**)
    *   **Type / Scope**: `@IntegrationTest`.
    *   **Proposed Changes**: Validar criação persistida em banco e falha de validação sem persistência.
51. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/application/castmember/update/UpdateCastMemberUseCaseIT.java` (**Create**)
    *   **Type / Scope**: `@IntegrationTest`.
    *   **Proposed Changes**: Validar atualização persistida, erro de validação preservando banco e `NotFoundException`.
52. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/application/castmember/delete/DeleteCastMemberUseCaseIT.java` (**Create**)
    *   **Type / Scope**: `@IntegrationTest`.
    *   **Proposed Changes**: Validar exclusão física e idempotência para ID inexistente.
53. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/get/GetCastMemberByIdUseCaseIT.java` (**Create**)
    *   **Type / Scope**: `@IntegrationTest`.
    *   **Proposed Changes**: Validar leitura de registro persistido e `NotFoundException`.
54. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/application/castmember/retrieve/list/ListCastMembersUseCaseIT.java` (**Create**)
    *   **Type / Scope**: `@IntegrationTest`.
    *   **Proposed Changes**: Validar listagem paginada, busca por `name` e ordenação contra banco real/H2.
55. `infrastructure/src/test/java/com/fullcycle/admin/catalogo/e2e/castmember/CastMemberE2ETest.java` (**Create**)
    *   **Type / Scope**: `@E2ETest` (Testcontainers MySQL + Flyway).
    *   **Proposed Changes**: Validar fluxo completo CRUD via HTTP contra MySQL containerizado (criação, listagem/paginação/ordenação, busca por ID, atualização, exclusão, `404`, `422` e `400` para enum inválido).
56. `README.md` (**Modify**)
    *   **Type / Scope**: Project Documentation.
    *   **Proposed Changes**: Adicionar a tabela de endpoints de Membros de Elenco (`/api/cast_members`) na seção `Endpoints Principais`, espelhando as tabelas de Categorias e Gêneros.

### Verification Plan

*   **Compilation/Build**: `./gradlew compileJava compileTestJava`
*   **Unit Tests (`domain` e `application`)**: `./gradlew :domain:test :application:test`
*   **Infrastructure Tests (Gateway, Controller, Jackson, Integration e E2E com Testcontainers)**: `./gradlew :infrastructure:test`
*   **Full Suite**: `./gradlew test` (todas as suítes verdes, incluindo regressão de `Category` e `Genre` com a nova regra no `GlobalExceptionHandler` e `MySQLCleanUpExtension`)
*   **Bootable Artifact Verification**: `./gradlew :infrastructure:bootJar`

--------------------------------------------------------------------------------

*Drafted with EGM*
