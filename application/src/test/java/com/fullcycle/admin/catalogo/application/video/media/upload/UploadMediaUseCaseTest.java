package com.fullcycle.admin.catalogo.application.video.media.upload;

import com.fullcycle.admin.catalogo.application.UseCaseTest;
import com.fullcycle.admin.catalogo.domain.Fixture;
import com.fullcycle.admin.catalogo.domain.exceptions.NotFoundException;
import com.fullcycle.admin.catalogo.domain.video.MediaResourceGateway;
import com.fullcycle.admin.catalogo.domain.video.VideoGateway;
import com.fullcycle.admin.catalogo.domain.video.VideoMediaType;
import com.fullcycle.admin.catalogo.domain.video.VideoResource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class UploadMediaUseCaseTest extends UseCaseTest {

    @InjectMocks
    private DefaultUploadMediaUseCase useCase;

    @Mock
    private MediaResourceGateway mediaResourceGateway;

    @Mock
    private VideoGateway videoGateway;

    @Override
    protected List<Object> getMocks() {
        return List.of(mediaResourceGateway, videoGateway);
    }

    @Test
    public void givenCmdToUpload_whenIsValid_shouldUpdateVideoMediaAndPersistIt() {
        final var aVideo = Fixture.Videos.systemDesign();
        final var expectedId = aVideo.getId();
        final var expectedType = VideoMediaType.VIDEO;
        final var expectedResource = Fixture.Videos.resource(expectedType);
        final var expectedVideoResource = VideoResource.with(expectedType, expectedResource);
        final var expectedMedia = Fixture.Videos.audioVideo(expectedType);

        when(videoGateway.findById(any())).thenReturn(Optional.of(aVideo));
        when(mediaResourceGateway.storeAudioVideo(any(), any())).thenReturn(expectedMedia);
        when(videoGateway.update(any())).thenAnswer(returnsFirstArg());

        final var aCmd = UploadMediaCommand.with(expectedId.getValue(), expectedVideoResource);
        final var actualOutput = useCase.execute(aCmd);

        Assertions.assertEquals(expectedType, actualOutput.mediaType());
        Assertions.assertEquals(expectedId.getValue(), actualOutput.videoId());

        verify(videoGateway).findById(eq(expectedId));
        verify(mediaResourceGateway).storeAudioVideo(eq(expectedId), eq(expectedVideoResource));
        verify(videoGateway).update(argThat(actualVideo ->
                Objects.equals(expectedMedia, actualVideo.getVideo().orElse(null))
        ));
    }

    @Test
    public void givenCmdToUpload_whenIsBanner_shouldUpdateBannerMediaAndPersistIt() {
        final var aVideo = Fixture.Videos.systemDesign();
        final var expectedId = aVideo.getId();
        final var expectedType = VideoMediaType.BANNER;
        final var expectedResource = Fixture.Videos.resource(expectedType);
        final var expectedVideoResource = VideoResource.with(expectedType, expectedResource);
        final var expectedMedia = Fixture.Videos.image(expectedType);

        when(videoGateway.findById(any())).thenReturn(Optional.of(aVideo));
        when(mediaResourceGateway.storeImage(any(), any())).thenReturn(expectedMedia);
        when(videoGateway.update(any())).thenAnswer(returnsFirstArg());

        final var aCmd = UploadMediaCommand.with(expectedId.getValue(), expectedVideoResource);
        final var actualOutput = useCase.execute(aCmd);

        Assertions.assertEquals(expectedType, actualOutput.mediaType());
        Assertions.assertEquals(expectedId.getValue(), actualOutput.videoId());

        verify(mediaResourceGateway).storeImage(eq(expectedId), eq(expectedVideoResource));
        verify(videoGateway).update(argThat(actualVideo ->
                Objects.equals(expectedMedia, actualVideo.getBanner().orElse(null))
        ));
    }

    @Test
    public void givenCmdToUpload_whenVideoIsNotFound_shouldReturnNotFound() {
        final var aVideo = Fixture.Videos.systemDesign();
        final var expectedId = aVideo.getId();
        final var expectedResource = VideoResource.with(
                VideoMediaType.VIDEO,
                Fixture.Videos.resource(VideoMediaType.VIDEO)
        );

        when(videoGateway.findById(any())).thenReturn(Optional.empty());

        final var aCmd = UploadMediaCommand.with(expectedId.getValue(), expectedResource);

        final var actualException = Assertions.assertThrows(
                NotFoundException.class,
                () -> useCase.execute(aCmd)
        );

        Assertions.assertEquals("Video with ID %s was not found".formatted(expectedId.getValue()), actualException.getMessage());
        verify(mediaResourceGateway, times(0)).storeAudioVideo(any(), any());
    }
}
