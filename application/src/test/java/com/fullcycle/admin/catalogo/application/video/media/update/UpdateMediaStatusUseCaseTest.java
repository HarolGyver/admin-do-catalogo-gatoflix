package com.fullcycle.admin.catalogo.application.video.media.update;

import com.fullcycle.admin.catalogo.application.UseCaseTest;
import com.fullcycle.admin.catalogo.domain.Fixture;
import com.fullcycle.admin.catalogo.domain.video.MediaStatus;
import com.fullcycle.admin.catalogo.domain.video.Video;
import com.fullcycle.admin.catalogo.domain.video.VideoGateway;
import com.fullcycle.admin.catalogo.domain.video.VideoMediaType;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.List;
import java.util.Optional;

import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class UpdateMediaStatusUseCaseTest extends UseCaseTest {

    @InjectMocks
    private DefaultUpdateMediaStatusUseCase useCase;

    @Mock
    private VideoGateway videoGateway;

    @Override
    protected List<Object> getMocks() {
        return List.of(videoGateway);
    }

    @Test
    public void givenCommandForVideo_whenIsValid_shouldUpdateStatusAndEncodedLocation() {
        final var expectedStatus = MediaStatus.COMPLETED;
        final var expectedFolder = "encoded_media";
        final var expectedFilename = "filename.mp4";
        final var expectedType = VideoMediaType.VIDEO;
        final var expectedMedia = Fixture.Videos.audioVideo(expectedType);

        final var aVideo = Fixture.Videos.systemDesign().updateVideoMedia(expectedMedia);
        final var expectedId = aVideo.getId();

        when(videoGateway.findById(any())).thenReturn(Optional.of(aVideo));
        when(videoGateway.update(any())).thenAnswer(returnsFirstArg());

        final var aCmd = UpdateMediaStatusCommand.with(
                expectedStatus,
                expectedId.getValue(),
                expectedMedia.id(),
                expectedFolder,
                expectedFilename
        );

        this.useCase.execute(aCmd);

        final var captor = ArgumentCaptor.forClass(Video.class);
        verify(videoGateway).update(captor.capture());

        final var actualVideo = captor.getValue();
        final var actualMedia = actualVideo.getVideo().orElseThrow();
        Assertions.assertEquals(expectedMedia.id(), actualMedia.id());
        Assertions.assertEquals(expectedStatus, actualMedia.status());
        Assertions.assertEquals(expectedFolder + "/" + expectedFilename, actualMedia.encodedLocation());
    }

    @Test
    public void givenCommandForTrailer_whenIsValidForProcessing_shouldUpdateStatusToProcessing() {
        final var expectedStatus = MediaStatus.PROCESSING;
        final var expectedType = VideoMediaType.TRAILER;
        final var expectedMedia = Fixture.Videos.audioVideo(expectedType);

        final var aVideo = Fixture.Videos.systemDesign().updateTrailerMedia(expectedMedia);
        final var expectedId = aVideo.getId();

        when(videoGateway.findById(any())).thenReturn(Optional.of(aVideo));
        when(videoGateway.update(any())).thenAnswer(returnsFirstArg());

        final var aCmd = UpdateMediaStatusCommand.with(
                expectedStatus,
                expectedId.getValue(),
                expectedMedia.id(),
                null,
                null
        );

        this.useCase.execute(aCmd);

        final var captor = ArgumentCaptor.forClass(Video.class);
        verify(videoGateway).update(captor.capture());

        final var actualTrailer = captor.getValue().getTrailer().orElseThrow();
        Assertions.assertEquals(MediaStatus.PROCESSING, actualTrailer.status());
        Assertions.assertTrue(actualTrailer.encodedLocation().isBlank());
    }

    @Test
    public void givenCommandForVideo_whenResourceIdDoesNotMatch_shouldDoNothing() {
        final var aVideo = Fixture.Videos.systemDesign()
                .updateVideoMedia(Fixture.Videos.audioVideo(VideoMediaType.VIDEO));

        when(videoGateway.findById(any())).thenReturn(Optional.of(aVideo));

        final var aCmd = UpdateMediaStatusCommand.with(
                MediaStatus.COMPLETED,
                aVideo.getId().getValue(),
                "random-non-matching-id",
                "encoded_media",
                "filename.mp4"
        );

        this.useCase.execute(aCmd);

        verify(videoGateway, times(0)).update(any());
    }
}
