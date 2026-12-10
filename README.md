# GatoFlix — Admin do Catálogo

Microsserviço backend responsável pela administração do catálogo de vídeos da plataforma GatoFlix, construído em Java 27 com **Clean Architecture**, **Domain-Driven Design (DDD)**, **OAuth2/OIDC (Keycloak)**, **Observabilidade ECS/ELK** e **CI/CD DevSecOps**.

---

## Arquitetura do Projeto

O projeto utiliza um multi-módulo **Gradle 9** com convenções compartilhadas (`build-logic/`), catálogo de versões (`gradle/libs.versions.toml`) e separação estrita de responsabilidades:

```text
admin-do-catalogo-gatoflix/
├── build-logic/     # Convention plugins Gradle (Java 27 toolchain, JaCoCo, tasks unitTests/integrationTests/e2eTests)
├── domain/          # Entidades, agregados, objetos de valor, validações, exceções e gateways (zero dependência de frameworks)
├── application/     # Casos de uso (UseCases), comandos, outputs e orquestração de regras de negócio
├── infrastructure/  # Spring Boot 4, Spring Security 7 (JWT/Keycloak), JPA/Hibernate, Flyway, MySQL, RabbitMQ, GCS, OpenAPI e testes
└── docker/elk/      # Configurações de observabilidade (Filebeat filestream/ndjson + Logstash Beats/KV)
```

---

## Tecnologias

- **Java 27** + **Gradle 9.9.1** (Wrapper, Version Catalog e `jacoco-report-aggregation`)
- **Spring Boot 4.2.0** (`webmvc`, `data-jpa`, `flyway`, `rabbitmq`, `security`, `oauth2-resource-server`, `actuator`)
- **Spring Security 7 + Keycloak 26.8.2** (OAuth2 Resource Server stateless com validação de assinatura JWKS, `issuer`, `audience` e RBAC por client)
- **MySQL** (desenvolvimento/produção e testes E2E com **Testcontainers**) + **H2** (escopo exclusivo de testes de integração/slice)
- **Flyway 12** para versionamento de migrations SQL (`infrastructure/src/main/resources/db/migration`)
- **RabbitMQ 4** (mensageria AMQP com DLX/DLQ e retries exponenciais para eventos `video.created` e `video.encoded`)
- **Google Cloud Storage (GCS)** para armazenamento de mídias de vídeo/imagem (com fallback `InMemoryStorageService` em dev)
- **Elastic Stack 9.6.0** (**Elasticsearch**, **Kibana**, **Logstash** com filtro `kv` restrito por allowlist e **Filebeat**) + **Spring Boot 4 ECS Structured Logging** nativo
- **Springdoc OpenAPI 3** (Swagger UI habilitado apenas fora de produção)
- **Vavr**, **JUnit 5**, **Mockito**, **DataFaker** e **JaCoCo 0.8.16**

---

## Pré-requisitos

- **Java 27** (JDK)
- **Docker** e **Docker Compose** (para subir a stack completa local e executar testes E2E com Testcontainers)

---

## Como Executar Localmente (Docker Compose)

O `docker-compose.yaml` sobe **8 containers** segmentados em **4 redes bridge isoladas** (Zero-Trust / Least Privilege) com todas as portas restritas a `127.0.0.1`:

| Rede | Serviços | Papel |
| --- | --- | --- |
| `gatoflix_app_net` | `app` | Rede da aplicação e futuros microsserviços / API Gateway |
| `gatoflix_infra_net` | `mysql`, `rabbitmq`, `app` | Banco de dados e mensageria isolados de IAM e ELK |
| `gatoflix_external_net` | `keycloak`, `app` | Provedor de identidade (OIDC/JWKS) sem acesso ao banco |
| `gatoflix_observability_net` | `elasticsearch`, `kibana`, `logstash`, `filebeat` | Stack ELK isolada (coleta logs da API via volume `:ro`, sem `docker.sock`) |

1. **Suba toda a stack (MySQL, RabbitMQ, Keycloak, ELK e API):**

   ```bash
   docker compose up -d --build
   ```

   *(Ou, para rodar a API direto pela JVM mantendo apenas as dependências no Docker:)*

   ```bash
   docker compose up -d mysql rabbitmq keycloak elasticsearch kibana logstash filebeat
   AMQP_ENABLED=true ./gradlew :infrastructure:bootRun --args='--spring.profiles.active=development'
   ```

   As migrations do Flyway são aplicadas automaticamente na inicialização da aplicação.

2. **Acessos locais (`127.0.0.1`):**
   - **API Base URL:** `http://localhost:8080/api`
   - **Actuator Health:** `http://localhost:8080/api/actuator/health`
   - **Swagger UI (`development`):** `http://localhost:8080/api/swagger-ui.html`
   - **OpenAPI JSON (`development`):** `http://localhost:8080/api/v3/api-docs`
   - **Keycloak Admin Console:** `http://localhost:8081` (`admin` / `admin`)
   - **Kibana (Logs ECS — Discover):** `http://localhost:5601/app/discover`
   - **Elasticsearch:** `http://localhost:9200`
   - **RabbitMQ Management:** `http://localhost:15672` (`guest` / `guest`)

---

## Segurança, Autenticação e RBAC

A API atua como **OAuth2 Resource Server** stateless (`SessionCreationPolicy.STATELESS`), validando tokens Bearer JWT emitidos pelo Keycloak (`jwk-set-uri`, `issuer-uri` e `audiences`). O conversor `KeycloakAuthoritiesConverter` extrai roles de `realm_access.roles` e apenas do client configurado em `resource_access.<KEYCLOAK_AUDIENCE>.roles`.

| Role | Permissões |
| --- | --- |
| `CATALOGO_ADMIN` | Acesso total a todos os endpoints do catálogo |
| `CATALOGO_CATEGORIES` | CRUD completo em `/api/categories/**` |
| `CATALOGO_GENRES` | CRUD completo em `/api/genres/**` |
| `CATALOGO_CAST_MEMBERS` | CRUD completo em `/api/cast_members/**` |
| `CATALOGO_VIDEOS` | CRUD completo e upload/download de mídias em `/api/videos/**` |

Endpoints públicos (sem autenticação): `/api/actuator/health/**`, `/api/actuator/info` e (somente em `development`) `/api/swagger-ui/**`, `/api/v3/api-docs/**`.

### Variáveis de Ambiente Principais

| Variável | Descrição | Valor padrão (`development`) |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Perfil Spring ativo (`production` por padrão no `Dockerfile`) | `development` (no Compose) |
| `SERVER_PORT` | Porta HTTP da aplicação | `8080` |
| `MYSQL_URL` | URL JDBC do MySQL | `jdbc:mysql://localhost:3306/adm_videos?...` |
| `MYSQL_USERNAME` | Usuário do banco | `root` |
| `MYSQL_PASSWORD` | Senha do banco | `123456` |
| `HIKARI_MAX_POOL_SIZE` | Tamanho máximo do pool HikariCP | `20` |
| `AMQP_ENABLED` | Habilita publicação/consumo AMQP no RabbitMQ | `false` (`true` em dev/prod) |
| `AMQP_HOST` / `AMQP_PORT` | Host e porta do RabbitMQ | `localhost` / `5672` |
| `AMQP_USERNAME` / `AMQP_PASSWORD` | Credenciais do RabbitMQ | `guest` / `guest` |
| `KEYCLOAK_HOST` | URL interna do Keycloak para busca do JWKS | `http://localhost:8081` |
| `KEYCLOAK_REALM` | Realm do Keycloak | `gatoflix` |
| `KEYCLOAK_ISSUER_URI` | Claim `iss` esperado no JWT | `http://localhost:8081/realms/gatoflix` |
| `KEYCLOAK_AUDIENCE` | Audience (`aud`) e client ID em `resource_access` | `gatoflix-admin-api` |
| `CORS_ALLOWED_ORIGINS` | Origens permitidas para CORS (lista separada por vírgula) | `http://localhost:3000` |
| `GOOGLE_CLOUD_STORAGE_ENABLED` | Ativa GCS (`false` usa `InMemoryStorageService`) | `false` (`true` em prod) |
| `GOOGLE_CLOUD_CREDENTIALS` | JSON da service account GCP em Base64 | *(vazio)* |
| `GOOGLE_CLOUD_STORAGE_BUCKET` | Nome do bucket GCS para mídias | `gatoflix-videos` |
| `MULTIPART_MAX_FILE_SIZE` / `MULTIPART_MAX_REQUEST_SIZE` | Limites de upload multipart | `50MB` / `100MB` |
| `LOGGING_FILE_NAME` | Caminho do arquivo de log ECS JSON | `/var/log/gatoflix/application.log` (no Compose) |

---

## Endpoints Principais

*(Paginação limitada a `perPage <= 100` em todos os endpoints de listagem, com allowlist de campos `sort` e escape de wildcards `LIKE`.)*

### Categorias (`/api/categories`)

| Método | Rota | Descrição |
| --- | --- | --- |
| `POST` | `/api/categories` | Cria uma nova categoria |
| `GET` | `/api/categories` | Lista categorias paginadas (`search`, `page`, `perPage`, `sort`, `dir`) |
| `GET` | `/api/categories/{id}` | Busca uma categoria por ID |
| `PUT` | `/api/categories/{id}` | Atualiza uma categoria por ID |
| `DELETE` | `/api/categories/{id}` | Remove uma categoria por ID |

### Gêneros (`/api/genres`)

| Método | Rota | Descrição |
| --- | --- | --- |
| `POST` | `/api/genres` | Cria um novo gênero |
| `GET` | `/api/genres` | Lista gêneros paginados (`search`, `page`, `perPage`, `sort`, `dir`) |
| `GET` | `/api/genres/{id}` | Busca um gênero por ID |
| `PUT` | `/api/genres/{id}` | Atualiza um gênero por ID |
| `DELETE` | `/api/genres/{id}` | Remove um gênero por ID |

### Membros de Elenco (`/api/cast_members`)

| Método | Rota | Descrição |
| --- | --- | --- |
| `POST` | `/api/cast_members` | Cria um novo membro de elenco (`ACTOR` ou `DIRECTOR`) |
| `GET` | `/api/cast_members` | Lista membros de elenco paginados (`search`, `page`, `perPage`, `sort`, `dir`) |
| `GET` | `/api/cast_members/{id}` | Busca um membro de elenco por ID |
| `PUT` | `/api/cast_members/{id}` | Atualiza um membro de elenco por ID |
| `DELETE` | `/api/cast_members/{id}` | Remove um membro de elenco por ID |

### Vídeos (`/api/videos`)

| Método | Rota | Descrição |
| --- | --- | --- |
| `POST` | `/api/videos` | Cria um vídeo (JSON parcial ou `multipart/form-data` com mídias) |
| `GET` | `/api/videos` | Lista vídeos paginados (`search`, `page`, `perPage`, `sort`, `dir`, `cast_members_ids`, `categories_ids`, `genres_ids`) |
| `GET` | `/api/videos/{id}` | Busca um vídeo por ID |
| `PUT` | `/api/videos/{id}` | Atualiza um vídeo por ID |
| `DELETE` | `/api/videos/{id}` | Remove um vídeo por ID e limpa suas mídias no storage |
| `POST` | `/api/videos/{id}/medias/{type}` | Faz upload de mídia (`VIDEO`, `TRAILER`, `BANNER`, `THUMBNAIL`, `THUMBNAIL_HALF`) |
| `GET` | `/api/videos/{id}/medias/{type}` | Baixa a mídia do vídeo com `Content-Disposition` sanitizado, `CSP` e `nosniff` |

---

## Executando os Testes e Cobertura

Os testes são organizados por tags JUnit 5 (os testes de API usam `SecurityMockMvcRequestPostProcessors.jwt()` via `ApiTest`):

- **Testes unitários (rápidos, sem Docker):**

  ```bash
  ./gradlew unitTests
  ```

- **Testes de integração / slice (H2 + MockMvc + AMQP mock, sem Docker):**

  ```bash
  ./gradlew integrationTests
  ```

- **Testes End-to-End (requer Docker / Testcontainers MySQL):**

  ```bash
  ./gradlew e2eTests
  ```

- **Suíte completa + relatório agregado de cobertura JaCoCo:**

  ```bash
  ./gradlew unitTests integrationTests e2eTests testCodeCoverageReport
  ```

  Relatório HTML gerado em `build/reports/jacoco/testCodeCoverageReport/html/index.html`.

---

## Build do Artefato e CI/CD

Para gerar o JAR executável (`build/libs/application.jar`):

```bash
./gradlew :infrastructure:bootJar
```

Os workflows de CI (`.github/workflows/ci.yml`) e CD (`.github/workflows/cd.yml`) utilizam workflows reutilizáveis centralizados em `HarolGyver/gatoflix-workflows` fixados por commit SHA imutável, executando:
- Build Java 27 + testes (`unitTests`, `integrationTests`, `e2eTests`) + JaCoCo agregado
- Scan de vulnerabilidades **Trivy FS** e **Trivy Image** com envio de resultados SARIF ao GitHub Security
- Build multi-stage com Buildx/GHA cache e publicação de imagens OCI no **GHCR** (`ghcr.io`) na `main` e em tags `v*.*.*`

---

## Checklist de Infraestrutura para Produção (Go-Live)

A camada de código e empacotamento (`Dockerfile`, Spring Security, validação de storage/AMQP, paginação, CI/CD) já está endurecida. Antes de ir para produção, garanta os seguintes controles de infraestrutura/ambiente:

- [ ] **TLS/HTTPS e Rate Limiting na borda:** configurar terminação TLS e rate limiting no API Gateway / reverse proxy (e exigir TLS nas conexões com MySQL, RabbitMQ e Keycloak).
- [ ] **Segurança no cluster Elastic de produção:** habilitar **X-Pack Security**, **TLS/mTLS** no transporte Beats (`Filebeat -> Logstash:5044`) e autenticação via **HTTPS + API Key** no Elasticsearch/Kibana *(não reutilizar o `docker-compose.yaml` local em produção)*.
- [ ] **Gestão de segredos e IAM:** injetar credenciais via Secret Manager / **GCP Workload Identity (ADC)**, restringir `CORS_ALLOWED_ORIGINS` aos domínios oficiais e garantir `SPRING_PROFILES_ACTIVE=production`.
- [ ] **Keycloak de produção:** rodar em modo `start` (não `start-dev`) com banco persistente dedicado, HTTPS estrito, `fullScopeAllowed: false` no client `gatoflix-admin-api` e audience mapper configurado.
- [ ] **Uploads de vídeos grandes (>50MB):** caso produção receba arquivos de vídeo multi-GB diretamente, migrar o fluxo de upload/download para streaming (`GCS WriteChannel/ReadChannel`) ou **GCS Signed URLs**.
