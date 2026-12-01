package com.fullcycle.admin.catalogo.infrastructure.video.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class VideoGenreId implements Serializable {

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "video_id", nullable = false, length = 32)
    private String videoId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "genre_id", nullable = false, length = 32)
    private String genreId;

    public VideoGenreId() {
    }

    private VideoGenreId(final String videoId, final String genreId) {
        this.videoId = videoId;
        this.genreId = genreId;
    }

    public static VideoGenreId from(final String videoId, final String genreId) {
        return new VideoGenreId(videoId, genreId);
    }

    public String getVideoId() {
        return videoId;
    }

    public void setVideoId(final String videoId) {
        this.videoId = videoId;
    }

    public String getGenreId() {
        return genreId;
    }

    public void setGenreId(final String genreId) {
        this.genreId = genreId;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final VideoGenreId that = (VideoGenreId) o;
        return Objects.equals(videoId, that.videoId) && Objects.equals(genreId, that.genreId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(videoId, genreId);
    }
}
