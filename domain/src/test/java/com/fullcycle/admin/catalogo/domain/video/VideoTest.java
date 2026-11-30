package com.fullcycle.admin.catalogo.domain.video;

import com.fullcycle.admin.catalogo.domain.Fixture;
import com.fullcycle.admin.catalogo.domain.castmember.CastMemberId;
import com.fullcycle.admin.catalogo.domain.category.CategoryId;
import com.fullcycle.admin.catalogo.domain.events.DomainEvent;
import com.fullcycle.admin.catalogo.domain.genre.GenreId;
import com.fullcycle.admin.catalogo.domain.utils.InstantUtils;
import com.fullcycle.admin.catalogo.domain.validation.handler.ThrowsValidationHandler;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Set;

public class VideoTest {

    @Test
    public void givenValidParams_whenCallsNewVideo_shouldInstantiate() {
        final var expectedTitle = "System Design Interviews";
        final var expectedDescription = """
                Disclaimer: o estudo de caso apresentado tem fins educacionais e representa nossas opiniões pessoais.
                Esse vídeo faz parte da Imersão Full Stack && Full Cycle.
                Para acessar todas as aulas, lives e desafios, acesse:
                https://imersao.fullcycle.com.br/
                """;
        final var expectedLaunchedAt = Year.of(2022);
        final var expectedDuration = 120.10;
        final var expectedOpened = false;
        final var expectedPublished = false;
        final var expectedRating = Rating.L;
        final var expectedCategories = Set.of(CategoryId.unique());
        final var expectedGenres = Set.of(GenreId.unique());
        final var expectedMembers = Set.of(CastMemberId.unique());

        final var actualVideo = Video.newVideo(
                expectedTitle,
                expectedDescription,
                expectedLaunchedAt,
                expectedDuration,
                expectedOpened,
                expectedPublished,
                expectedRating,
                expectedCategories,
                expectedGenres,
                expectedMembers
        );

        Assertions.assertNotNull(actualVideo);
        Assertions.assertNotNull(actualVideo.getId());
        Assertions.assertNotNull(actualVideo.getCreatedAt());
        Assertions.assertNotNull(actualVideo.getUpdatedAt());
        Assertions.assertEquals(actualVideo.getCreatedAt(), actualVideo.getUpdatedAt());
        Assertions.assertEquals(expectedTitle, actualVideo.getTitle());
        Assertions.assertEquals(expectedDescription, actualVideo.getDescription());
        Assertions.assertEquals(expectedLaunchedAt, actualVideo.getLaunchedAt());
        Assertions.assertEquals(expectedDuration, actualVideo.getDuration());
        Assertions.assertEquals(expectedOpened, actualVideo.getOpened());
        Assertions.assertEquals(expectedPublished, actualVideo.getPublished());
        Assertions.assertEquals(expectedRating, actualVideo.getRating());
        Assertions.assertEquals(expectedCategories, actualVideo.getCategories());
        Assertions.assertEquals(expectedGenres, actualVideo.getGenres());
        Assertions.assertEquals(expectedMembers, actualVideo.getCastMembers());
        Assertions.assertTrue(actualVideo.getVideo().isEmpty());
        Assertions.assertTrue(actualVideo.getTrailer().isEmpty());
        Assertions.assertTrue(actualVideo.getBanner().isEmpty());
        Assertions.assertTrue(actualVideo.getThumbnail().isEmpty());
        Assertions.assertTrue(actualVideo.getThumbnailHalf().isEmpty());
        Assertions.assertTrue(actualVideo.getDomainEvents().isEmpty());

        Assertions.assertDoesNotThrow(() -> actualVideo.validate(new ThrowsValidationHandler()));
    }

    @Test
    public void givenValidVideo_whenCallsUpdate_shouldReturnUpdated() {
        final var initialTime = InstantUtils.now().minus(1, ChronoUnit.SECONDS);
        final var aVideo = Video.with(
                VideoId.unique(),
                "Old title",
                "Old description",
                Year.of(2020),
                10.0,
                false,
                false,
                Rating.ER,
                initialTime,
                initialTime,
                null,
                null,
                null,
                null,
                null,
                Set.of(CategoryId.unique()),
                Set.of(GenreId.unique()),
                Set.of(CastMemberId.unique())
        );

        final var expectedTitle = Fixture.title();
        final var expectedDescription = Fixture.Videos.description();
        final var expectedLaunchedAt = Year.of(Fixture.year());
        final var expectedDuration = Fixture.duration();
        final var expectedOpened = true;
        final var expectedPublished = true;
        final var expectedRating = Fixture.Videos.rating();
        final var expectedCategories = Set.of(CategoryId.unique());
        final var expectedGenres = Set.of(GenreId.unique());
        final var expectedMembers = Set.of(CastMemberId.unique());

        final var actualVideo = Video.with(aVideo).update(
                expectedTitle,
                expectedDescription,
                expectedLaunchedAt,
                expectedDuration,
                expectedOpened,
                expectedPublished,
                expectedRating,
                expectedCategories,
                expectedGenres,
                expectedMembers
        );

        Assertions.assertEquals(aVideo.getId(), actualVideo.getId());
        Assertions.assertEquals(expectedTitle, actualVideo.getTitle());
        Assertions.assertEquals(expectedDescription, actualVideo.getDescription());
        Assertions.assertEquals(expectedLaunchedAt, actualVideo.getLaunchedAt());
        Assertions.assertEquals(expectedDuration, actualVideo.getDuration());
        Assertions.assertEquals(expectedOpened, actualVideo.getOpened());
        Assertions.assertEquals(expectedPublished, actualVideo.getPublished());
        Assertions.assertEquals(expectedRating, actualVideo.getRating());
        Assertions.assertEquals(expectedCategories, actualVideo.getCategories());
        Assertions.assertEquals(expectedGenres, actualVideo.getGenres());
        Assertions.assertEquals(expectedMembers, actualVideo.getCastMembers());
        Assertions.assertEquals(aVideo.getCreatedAt(), actualVideo.getCreatedAt());
        Assertions.assertTrue(aVideo.getUpdatedAt().isBefore(actualVideo.getUpdatedAt()));
        Assertions.assertDoesNotThrow(() -> actualVideo.validate(new ThrowsValidationHandler()));
    }

    @Test
    public void givenValidVideo_whenCallsUpdateVideoMedia_shouldRegisterDomainEventAndPublishIt() {
        final var aVideo = Fixture.video();
        final var expectedMedia = Fixture.Videos.audioVideo(VideoMediaType.VIDEO);

        aVideo.updateVideoMedia(expectedMedia);

        Assertions.assertEquals(expectedMedia, aVideo.getVideo().orElseThrow());
        Assertions.assertEquals(1, aVideo.getDomainEvents().size());

        final var published = new ArrayList<DomainEvent>();
        aVideo.publishDomainEvents(published::add);

        Assertions.assertEquals(1, published.size());
        Assertions.assertInstanceOf(VideoMediaCreated.class, published.get(0));
        final var event = (VideoMediaCreated) published.get(0);
        Assertions.assertEquals(aVideo.getId().getValue(), event.resourceId());
        Assertions.assertEquals(expectedMedia.rawLocation(), event.filePath());
        Assertions.assertTrue(aVideo.getDomainEvents().isEmpty());
    }

    @Test
    public void givenValidVideo_whenCallsProcessingAndCompleted_shouldUpdateMediaStatus() {
        final var aVideo = Fixture.video();
        final var aVideoMedia = Fixture.Videos.audioVideo(VideoMediaType.VIDEO);
        final var aTrailerMedia = Fixture.Videos.audioVideo(VideoMediaType.TRAILER);

        aVideo.updateVideoMedia(aVideoMedia);
        aVideo.updateTrailerMedia(aTrailerMedia);

        aVideo.processing(VideoMediaType.VIDEO);
        aVideo.processing(VideoMediaType.TRAILER);

        Assertions.assertEquals(MediaStatus.PROCESSING, aVideo.getVideo().orElseThrow().status());
        Assertions.assertEquals(MediaStatus.PROCESSING, aVideo.getTrailer().orElseThrow().status());

        aVideo.completed(VideoMediaType.VIDEO, "/encoded/video.mp4");
        aVideo.completed(VideoMediaType.TRAILER, "/encoded/trailer.mp4");

        Assertions.assertEquals(MediaStatus.COMPLETED, aVideo.getVideo().orElseThrow().status());
        Assertions.assertEquals("/encoded/video.mp4", aVideo.getVideo().orElseThrow().encodedLocation());
        Assertions.assertEquals(MediaStatus.COMPLETED, aVideo.getTrailer().orElseThrow().status());
        Assertions.assertEquals("/encoded/trailer.mp4", aVideo.getTrailer().orElseThrow().encodedLocation());
    }

    @Test
    public void givenValidVideo_whenCallsUpdateImages_shouldUpdateBannerAndThumbnails() {
        final var aVideo = Fixture.video();
        final var banner = Fixture.Videos.image(VideoMediaType.BANNER);
        final var thumb = Fixture.Videos.image(VideoMediaType.THUMBNAIL);
        final var thumbHalf = Fixture.Videos.image(VideoMediaType.THUMBNAIL_HALF);

        aVideo.updateBannerMedia(banner);
        aVideo.updateThumbnailMedia(thumb);
        aVideo.updateThumbnailHalfMedia(thumbHalf);

        Assertions.assertEquals(banner, aVideo.getBanner().orElseThrow());
        Assertions.assertEquals(thumb, aVideo.getThumbnail().orElseThrow());
        Assertions.assertEquals(thumbHalf, aVideo.getThumbnailHalf().orElseThrow());
    }
}