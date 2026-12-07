package com.fullcycle.admin.catalogo.e2e.video;

import com.fullcycle.admin.catalogo.ApiTest;
import com.fullcycle.admin.catalogo.E2ETest;
import com.fullcycle.admin.catalogo.domain.Fixture;
import com.fullcycle.admin.catalogo.domain.castmember.CastMemberType;
import com.fullcycle.admin.catalogo.e2e.MockDsl;
import com.fullcycle.admin.catalogo.infrastructure.castmember.persistence.CastMemberRepository;
import com.fullcycle.admin.catalogo.infrastructure.category.persistence.CategoryRepository;
import com.fullcycle.admin.catalogo.infrastructure.genre.persistence.GenreRepository;
import com.fullcycle.admin.catalogo.infrastructure.video.models.CreateVideoRequest;
import com.fullcycle.admin.catalogo.infrastructure.video.models.UpdateVideoRequest;
import com.fullcycle.admin.catalogo.infrastructure.video.persistence.VideoRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@E2ETest
@Testcontainers
public class VideoE2ETest implements MockDsl {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private VideoRepository videoRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private GenreRepository genreRepository;

    @Autowired
    private CastMemberRepository castMemberRepository;

    @Container
    @ServiceConnection
    @SuppressWarnings("resource")
    private static final MySQLContainer MYSQL_CONTAINER = new MySQLContainer("mysql:latest")
            .withPassword("123456")
            .withUsername("root")
            .withDatabaseName("adm_videos");

    @Override
    public MockMvc mvc() {
        return this.mvc;
    }

    @Override
    public ObjectMapper mapper() {
        return this.mapper;
    }

    @BeforeEach
    void cleanUp() {
        this.videoRepository.deleteAll();
        this.genreRepository.deleteAll();
        this.categoryRepository.deleteAll();
        this.castMemberRepository.deleteAll();
    }

    @Test
    public void asACatalogAdminIShouldBeAbleToManageAVideoEndToEnd() throws Exception {
        Assertions.assertTrue(MYSQL_CONTAINER.isRunning());

        final var categoryId = givenACategory("Aulas", "Aulas de engenharia", true);
        final var genreId = givenAGenre("Tech", true, List.of(categoryId));
        final var memberId = givenACastMember("Wesley", CastMemberType.ACTOR);

        final var createRequest = new CreateVideoRequest(
                "System Design Interviews",
                Fixture.Videos.description(),
                120.5,
                2022,
                false,
                false,
                "L",
                Set.of(memberId.getValue()),
                Set.of(categoryId.getValue()),
                Set.of(genreId.getValue())
        );

        final var location = this.mvc.perform(post("/videos")
                        .with(ApiTest.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getHeader("Location");

        Assertions.assertNotNull(location);
        final var videoId = location.replace("/videos/", "");

        this.mvc.perform(get("/videos/{id}", videoId).with(ApiTest.admin()).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", equalTo(videoId)))
                .andExpect(jsonPath("$.title", equalTo("System Design Interviews")))
                .andExpect(jsonPath("$.rating", equalTo("L")))
                .andExpect(jsonPath("$.categories_id", hasSize(1)))
                .andExpect(jsonPath("$.genres_id", hasSize(1)))
                .andExpect(jsonPath("$.cast_members_id", hasSize(1)));

        final var mediaBytes = "FAKE-MP4-CONTENT".getBytes();
        final var file = new MockMultipartFile("media_file", "video.mp4", "video/mp4", mediaBytes);

        this.mvc.perform(multipart("/videos/{id}/medias/{type}", videoId, "VIDEO").file(file).with(ApiTest.admin()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.video_id", equalTo(videoId)))
                .andExpect(jsonPath("$.media_type", equalTo("VIDEO")));

        this.mvc.perform(get("/videos/{id}/medias/{type}", videoId, "VIDEO").with(ApiTest.admin()))
                .andExpect(status().isOk())
                .andExpect(content().bytes(mediaBytes));

        final var updateRequest = new UpdateVideoRequest(
                "System Design Updated",
                "Updated description",
                90.0,
                2023,
                true,
                true,
                "12",
                Set.of(memberId.getValue()),
                Set.of(categoryId.getValue()),
                Set.of(genreId.getValue())
        );

        this.mvc.perform(put("/videos/{id}", videoId)
                        .with(ApiTest.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", equalTo(videoId)));

        this.mvc.perform(get("/videos")
                        .with(ApiTest.admin())
                        .queryParam("search", "Updated")
                        .queryParam("categories_ids", categoryId.getValue())
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total", equalTo(1)))
                .andExpect(jsonPath("$.items[0].title", equalTo("System Design Updated")));

        this.mvc.perform(delete("/videos/{id}", videoId).with(ApiTest.admin()))
                .andExpect(status().isNoContent());

        Assertions.assertEquals(0, videoRepository.count());
    }
}
