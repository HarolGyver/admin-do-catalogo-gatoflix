package com.fullcycle.admin.catalogo.infrastructure.video.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class VideoCastMemberId implements Serializable {

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "video_id", nullable = false, length = 32)
    private String videoId;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "cast_member_id", nullable = false, length = 32)
    private String castMemberId;

    public VideoCastMemberId() {
    }

    private VideoCastMemberId(final String videoId, final String castMemberId) {
        this.videoId = videoId;
        this.castMemberId = castMemberId;
    }

    public static VideoCastMemberId from(final String videoId, final String castMemberId) {
        return new VideoCastMemberId(videoId, castMemberId);
    }

    public String getVideoId() {
        return videoId;
    }

    public void setVideoId(final String videoId) {
        this.videoId = videoId;
    }

    public String getCastMemberId() {
        return castMemberId;
    }

    public void setCastMemberId(final String castMemberId) {
        this.castMemberId = castMemberId;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final VideoCastMemberId that = (VideoCastMemberId) o;
        return Objects.equals(videoId, that.videoId) && Objects.equals(castMemberId, that.castMemberId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(videoId, castMemberId);
    }
}
