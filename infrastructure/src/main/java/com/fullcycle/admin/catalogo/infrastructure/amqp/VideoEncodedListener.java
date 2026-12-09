package com.fullcycle.admin.catalogo.infrastructure.amqp;

import com.fullcycle.admin.catalogo.application.video.media.update.UpdateMediaStatusCommand;
import com.fullcycle.admin.catalogo.application.video.media.update.UpdateMediaStatusUseCase;
import com.fullcycle.admin.catalogo.domain.video.MediaStatus;
import com.fullcycle.admin.catalogo.infrastructure.video.models.VideoEncoderCompleted;
import com.fullcycle.admin.catalogo.infrastructure.video.models.VideoEncoderError;
import com.fullcycle.admin.catalogo.infrastructure.video.models.VideoEncoderResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Objects;

@Component
@ConditionalOnProperty(prefix = "amqp", name = "enabled", havingValue = "true")
public class VideoEncodedListener {

    private static final Logger LOG = LoggerFactory.getLogger(VideoEncodedListener.class);

    public static final String LISTENER_ID = "videoEncodedListener";

    private final UpdateMediaStatusUseCase updateMediaStatusUseCase;
    private final ObjectMapper mapper;

    public VideoEncodedListener(
            final UpdateMediaStatusUseCase updateMediaStatusUseCase,
            final ObjectMapper mapper
    ) {
        this.updateMediaStatusUseCase = Objects.requireNonNull(updateMediaStatusUseCase);
        this.mapper = Objects.requireNonNull(mapper);
    }

    @RabbitListener(id = LISTENER_ID, queues = "${amqp.queues.video-encoded.queue}")
    public void onVideoEncodedMessage(@Payload final String message) {
        final var aResult = this.mapper.readValue(message, VideoEncoderResult.class);

        switch (aResult) {
            case VideoEncoderCompleted dto -> {
                if (dto.video() == null) {
                    LOG.warn("[message:video.listener.income] [status:invalid] [videoId:{}] missing video metadata", dto.id());
                    return;
                }
                LOG.info("[message:video.listener.income] [status:completed] [videoId:{}] [resourceId:{}]",
                        dto.id(), dto.video().resourceId());
                final var aCmd = UpdateMediaStatusCommand.with(
                        MediaStatus.COMPLETED,
                        dto.id(),
                        dto.video().resourceId(),
                        dto.video().encodedVideoFolder(),
                        dto.video().filePath()
                );
                this.updateMediaStatusUseCase.execute(aCmd);
            }
            case VideoEncoderError err ->
                    LOG.error("[message:video.listener.income] [status:error] [error:{}]", err.error());
        }
    }
}
