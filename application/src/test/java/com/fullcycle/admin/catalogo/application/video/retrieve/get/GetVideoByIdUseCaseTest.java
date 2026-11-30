package com.fullcycle.admin.catalogo.application.video.retrieve.get;

import com.fullcycle.admin.catalogo.application.UseCaseTest;
import com.fullcycle.admin.catalogo.domain.Fixture;
import com.fullcycle.admin.catalogo.domain.exceptions.NotFoundException;
import com.fullcycle.admin.catalogo.domain.video.VideoGateway;
import com.fullcycle.admin.catalogo.domain.video.VideoId;
import com.fullcycle.admin.catalogo.domain.video.VideoMediaType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

public class GetVideoByIdUseCaseTest extends UseCaseTest {

    @InjectMocks
    private DefaultGetVideoByIdUseCase useCase;

    @Mock
    private VideoGateway videoGateway;

    @Override
    protected List<Object> getMocks() {
        return List.of(videoGateway);
    }

    @Test
    public void givenAValidId_whenCallsGetVideo_shouldReturnIt() {
        final var aVideo = Fixture.video()
                .updateVideoMedia(Fixture.Videos.audioVideo(VideoMediaType.VIDEO))
                .updateTrailerMedia(Fixture.Videos.audioVideo(VideoMediaType.TRAILER))
                .updateBannerMedia(Fixture.Videos.image(VideoMediaType.BANNER))
                .updateThumbnailMedia(Fixture.Videos.image(VideoMediaType.THUMBNAIL))
                .updateThumbnailHalfMedia(Fixture.Videos.image(VideoMediaType.THUMBNAIL_HALF));

        when(videoGateway.findById(any())).thenReturn(Optional.of(aVideo));

        final var actualVideo = this.useCase.execute(aVideo.getId().getValue());

        Assertions.assertEquals(aVideo.getId().getValue(), actualVideo.id());
        Assertions.assertEquals(aVideo.getTitle(), actualVideo.title());
        Assertions.assertEquals(aVideo.getDescription(), actualVideo.description());
        Assertions.assertEquals(aVideo.getLaunchedAt().getValue(), actualVideo.launchedAt());
        Assertions.assertEquals(aVideo.getDuration(), actualVideo.duration());
        Assertions.assertEquals(aVideo.getOpened(), actualVideo.opened());
        Assertions.assertEquals(aVideo.getPublished(), actualVideo.published());
        Assertions.assertEquals(aVideo.getRating(), actualVideo.rating());
        Assertions.assertEquals(asString(aVideo.getCategories()), actualVideo.categories());
        Assertions.assertEquals(asString(aVideo.getGenres()), actualVideo.genres());
        Assertions.assertEquals(asString(aVideo.getCastMembers()), actualVideo.castMembers());
        Assertions.assertEquals(aVideo.getVideo().orElseThrow(), actualVideo.video());
        Assertions.assertEquals(aVideo.getTrailer().orElseThrow(), actualVideo.trailer());
        Assertions.assertEquals(aVideo.getBanner().orElseThrow(), actualVideo.banner());
        Assertions.assertEquals(aVideo.getThumbnail().orElseThrow(), actualVideo.thumbnail());
        Assertions.assertEquals(aVideo.getThumbnailHalf().orElseThrow(), actualVideo.thumbnailHalf());
    }

    @Test
    public void givenInvalidId_whenCallsGetVideo_shouldReturnNotFound() {
        final var expectedId = VideoId.from("123");

        when(videoGateway.findById(any())).thenReturn(Optional.empty());

        final var actualError = Assertions.assertThrows(
                NotFoundException.class,
                () -> this.useCase.execute(expectedId.getValue())
        );

        Assertions.assertEquals("Video with ID 123 was not found", actualError.getMessage());
    }
}
