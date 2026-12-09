package com.fullcycle.admin.catalogo.application.video.media.update;

import com.fullcycle.admin.catalogo.domain.exceptions.NotFoundException;
import com.fullcycle.admin.catalogo.domain.video.AudioVideoMedia;
import com.fullcycle.admin.catalogo.domain.video.MediaStatus;
import com.fullcycle.admin.catalogo.domain.video.Video;
import com.fullcycle.admin.catalogo.domain.video.VideoGateway;
import com.fullcycle.admin.catalogo.domain.video.VideoId;
import com.fullcycle.admin.catalogo.domain.video.VideoMediaType;

import java.util.Objects;

public class DefaultUpdateMediaStatusUseCase extends UpdateMediaStatusUseCase {

    private final VideoGateway videoGateway;

    public DefaultUpdateMediaStatusUseCase(final VideoGateway videoGateway) {
        this.videoGateway = Objects.requireNonNull(videoGateway);
    }

    @Override
    public void execute(final UpdateMediaStatusCommand aCmd) {
        final var anId = VideoId.from(aCmd.videoId());
        final var aResourceId = aCmd.resourceId();
        final var folder = aCmd.folder();
        final var filename = aCmd.filename();

        final var aVideo = this.videoGateway.findById(anId)
                .orElseThrow(() -> NotFoundException.with(Video.class, anId));

        final var encodedPath = aCmd.status() == MediaStatus.COMPLETED
                ? buildSafeEncodedPath(folder, filename)
                : "";

        if (matches(aResourceId, aVideo.getVideo().orElse(null))) {
            updateVideo(VideoMediaType.VIDEO, aCmd.status(), aVideo, encodedPath);
        } else if (matches(aResourceId, aVideo.getTrailer().orElse(null))) {
            updateVideo(VideoMediaType.TRAILER, aCmd.status(), aVideo, encodedPath);
        }
    }

    private static String buildSafeEncodedPath(final String folder, final String filename) {
        if (isUnsafePathSegment(folder) || isUnsafePathSegment(filename)) {
            throw new IllegalArgumentException("Invalid encoded media path");
        }
        return "%s/%s".formatted(folder, filename);
    }

    private static boolean isUnsafePathSegment(final String value) {
        return value == null
                || value.isBlank()
                || value.startsWith("/")
                || value.contains("..")
                || value.contains("\\")
                || value.contains("://");
    }

    private void updateVideo(
            final VideoMediaType aType,
            final MediaStatus aStatus,
            final Video aVideo,
            final String encodedPath
    ) {
        switch (aStatus) {
            case PROCESSING -> aVideo.processing(aType);
            case COMPLETED -> aVideo.completed(aType, encodedPath);
            default -> {
            }
        }
        this.videoGateway.update(aVideo);
    }

    private boolean matches(final String anId, final AudioVideoMedia aMedia) {
        if (aMedia == null) {
            return false;
        }
        return aMedia.id().equals(anId);
    }
}
