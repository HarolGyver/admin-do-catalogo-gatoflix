package com.fullcycle.admin.catalogo.infrastructure.api;

import com.fullcycle.admin.catalogo.ApiTest;
import com.fullcycle.admin.catalogo.ControllerTest;
import com.fullcycle.admin.catalogo.application.castmember.create.CreateCastMemberUseCase;
import com.fullcycle.admin.catalogo.application.castmember.delete.DeleteCastMemberUseCase;
import com.fullcycle.admin.catalogo.application.castmember.retrieve.get.GetCastMemberByIdUseCase;
import com.fullcycle.admin.catalogo.application.castmember.retrieve.list.ListCastMembersUseCase;
import com.fullcycle.admin.catalogo.application.castmember.update.UpdateCastMemberUseCase;
import com.fullcycle.admin.catalogo.application.category.create.CreateCategoryUseCase;
import com.fullcycle.admin.catalogo.application.category.delete.DeleteCategoryUseCase;
import com.fullcycle.admin.catalogo.application.category.retrieve.get.GetCategoryByIdUseCase;
import com.fullcycle.admin.catalogo.application.category.retrieve.list.ListCategoriesUseCase;
import com.fullcycle.admin.catalogo.application.category.update.UpdateCategoryUseCase;
import com.fullcycle.admin.catalogo.application.genre.create.CreateGenreUseCase;
import com.fullcycle.admin.catalogo.application.genre.delete.DeleteGenreUseCase;
import com.fullcycle.admin.catalogo.application.genre.retrieve.get.GetGenreByIdUseCase;
import com.fullcycle.admin.catalogo.application.genre.retrieve.list.ListGenresUseCase;
import com.fullcycle.admin.catalogo.application.genre.update.UpdateGenreUseCase;
import com.fullcycle.admin.catalogo.application.video.create.CreateVideoUseCase;
import com.fullcycle.admin.catalogo.application.video.delete.DeleteVideoUseCase;
import com.fullcycle.admin.catalogo.application.video.media.get.GetMediaUseCase;
import com.fullcycle.admin.catalogo.application.video.media.upload.UploadMediaUseCase;
import com.fullcycle.admin.catalogo.application.video.retrieve.get.GetVideoByIdUseCase;
import com.fullcycle.admin.catalogo.application.video.retrieve.list.ListVideosUseCase;
import com.fullcycle.admin.catalogo.application.video.update.UpdateVideoUseCase;
import com.fullcycle.admin.catalogo.domain.pagination.Pagination;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ControllerTest(controllers = {CategoryAPI.class, GenreAPI.class, CastMemberAPI.class, VideoAPI.class})
class SecurityRBACTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean private CreateCategoryUseCase createCategoryUseCase;
    @MockitoBean private GetCategoryByIdUseCase getCategoryByIdUseCase;
    @MockitoBean private UpdateCategoryUseCase updateCategoryUseCase;
    @MockitoBean private DeleteCategoryUseCase deleteCategoryUseCase;
    @MockitoBean private ListCategoriesUseCase listCategoriesUseCase;

    @MockitoBean private CreateGenreUseCase createGenreUseCase;
    @MockitoBean private GetGenreByIdUseCase getGenreByIdUseCase;
    @MockitoBean private UpdateGenreUseCase updateGenreUseCase;
    @MockitoBean private DeleteGenreUseCase deleteGenreUseCase;
    @MockitoBean private ListGenresUseCase listGenresUseCase;

    @MockitoBean private CreateCastMemberUseCase createCastMemberUseCase;
    @MockitoBean private GetCastMemberByIdUseCase getCastMemberByIdUseCase;
    @MockitoBean private UpdateCastMemberUseCase updateCastMemberUseCase;
    @MockitoBean private DeleteCastMemberUseCase deleteCastMemberUseCase;
    @MockitoBean private ListCastMembersUseCase listCastMembersUseCase;

    @MockitoBean private CreateVideoUseCase createVideoUseCase;
    @MockitoBean private GetVideoByIdUseCase getVideoByIdUseCase;
    @MockitoBean private UpdateVideoUseCase updateVideoUseCase;
    @MockitoBean private DeleteVideoUseCase deleteVideoUseCase;
    @MockitoBean private ListVideosUseCase listVideosUseCase;
    @MockitoBean private GetMediaUseCase getMediaUseCase;
    @MockitoBean private UploadMediaUseCase uploadMediaUseCase;

    @Test
    void givenNoToken_whenCallsProtectedEndpoints_shouldReturnUnauthorized() throws Exception {
        this.mvc.perform(get("/categories")).andExpect(status().isUnauthorized());
        this.mvc.perform(get("/genres")).andExpect(status().isUnauthorized());
        this.mvc.perform(get("/cast_members")).andExpect(status().isUnauthorized());
        this.mvc.perform(get("/videos")).andExpect(status().isUnauthorized());
    }

    @Test
    void givenCategoriesRole_whenCallsCategories_shouldReturnOk_andOtherEndpointsForbidden() throws Exception {
        when(this.listCategoriesUseCase.execute(any()))
                .thenReturn(new Pagination<>(0, 10, 0, List.of()));

        this.mvc.perform(get("/categories").with(ApiTest.categories())).andExpect(status().isOk());
        this.mvc.perform(get("/genres").with(ApiTest.categories())).andExpect(status().isForbidden());
        this.mvc.perform(get("/cast_members").with(ApiTest.categories())).andExpect(status().isForbidden());
        this.mvc.perform(get("/videos").with(ApiTest.categories())).andExpect(status().isForbidden());
    }

    @Test
    void givenAdminRole_whenCallsAnyEndpoint_shouldReturnOk() throws Exception {
        when(this.listCategoriesUseCase.execute(any())).thenReturn(new Pagination<>(0, 10, 0, List.of()));
        when(this.listGenresUseCase.execute(any())).thenReturn(new Pagination<>(0, 10, 0, List.of()));
        when(this.listCastMembersUseCase.execute(any())).thenReturn(new Pagination<>(0, 10, 0, List.of()));
        when(this.listVideosUseCase.execute(any())).thenReturn(new Pagination<>(0, 25, 0, List.of()));

        this.mvc.perform(get("/categories").with(ApiTest.admin())).andExpect(status().isOk());
        this.mvc.perform(get("/genres").with(ApiTest.admin())).andExpect(status().isOk());
        this.mvc.perform(get("/cast_members").with(ApiTest.admin())).andExpect(status().isOk());
        this.mvc.perform(get("/videos").with(ApiTest.admin())).andExpect(status().isOk());
    }
}
