package com.fullcycle.admin.catalogo.infrastructure.amqp;

import com.fullcycle.admin.catalogo.application.video.media.update.UpdateMediaStatusCommand;
import com.fullcycle.admin.catalogo.application.video.media.update.UpdateMediaStatusUseCase;
import com.fullcycle.admin.catalogo.domain.UnitTest;
import com.fullcycle.admin.catalogo.domain.utils.IdUtils;
import com.fullcycle.admin.catalogo.domain.video.MediaStatus;
import com.fullcycle.admin.catalogo.infrastructure.video.models.VideoEncoderCompleted;
import com.fullcycle.admin.catalogo.infrastructure.video.models.VideoEncoderError;
import com.fullcycle.admin.catalogo.infrastructure.video.models.VideoMessage;
import com.fullcycle.admin.catalogo.infrastructure.video.models.VideoMetadata;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import tools.jackson.databind.ObjectMapper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

public class VideoEncodedListenerTest extends UnitTest {

    private UpdateMediaStatusUseCase updateMediaStatusUseCase;
    private ObjectMapper mapper;
    private VideoEncodedListener listener;

    @BeforeEach
    void setUp() {
        this.updateMediaStatusUseCase = Mockito.mock(UpdateMediaStatusUseCase.class);
        this.mapper = new ObjectMapper();
        this.listener = new VideoEncodedListener(updateMediaStatusUseCase, mapper);
    }

    @Test
    void givenCompletedResult_whenCallsOnVideoEncodedMessage_shouldInvokeUpdateMediaStatusUseCase() {
        final var expectedId = IdUtils.uuid();
        final var expectedOutputBucket = "gatoflix-bucket";
        final var expectedEncoderVideoFolder = "encoded-folder";
        final var expectedResourceId = IdUtils.uuid();
        final var expectedFilePath = "video.mp4";
        final var expectedMetadata = new VideoMetadata(expectedEncoderVideoFolder, expectedResourceId, expectedFilePath);

        final var payload = this.mapper.writeValueAsString(
                new VideoEncoderCompleted(expectedId, expectedOutputBucket, expectedMetadata)
        );

        this.listener.onVideoEncodedMessage(payload);

        final var captor = ArgumentCaptor.forClass(UpdateMediaStatusCommand.class);
        verify(this.updateMediaStatusUseCase, times(1)).execute(captor.capture());

        final var actualCmd = captor.getValue();
        Assertions.assertEquals(MediaStatus.COMPLETED, actualCmd.status());
        Assertions.assertEquals(expectedId, actualCmd.videoId());
        Assertions.assertEquals(expectedResourceId, actualCmd.resourceId());
        Assertions.assertEquals(expectedEncoderVideoFolder, actualCmd.folder());
        Assertions.assertEquals(expectedFilePath, actualCmd.filename());
    }

    @Test
    void givenErrorResult_whenCallsOnVideoEncodedMessage_shouldNotInvokeUseCase() {
        final var expectedError = new VideoEncoderError(
                new VideoMessage(IdUtils.uuid(), "video.mp4"),
                "Resource not found"
        );
        final var payload = this.mapper.writeValueAsString(expectedError);

        this.listener.onVideoEncodedMessage(payload);

        verify(this.updateMediaStatusUseCase, times(0)).execute(any());
    }
}
