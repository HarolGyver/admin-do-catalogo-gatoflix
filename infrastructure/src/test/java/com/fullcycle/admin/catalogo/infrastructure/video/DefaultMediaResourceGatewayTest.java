package com.fullcycle.admin.catalogo.infrastructure.video;

import com.fullcycle.admin.catalogo.IntegrationTest;
import com.fullcycle.admin.catalogo.domain.video.MediaResourceGateway;
import com.fullcycle.admin.catalogo.domain.video.MediaStatus;
import com.fullcycle.admin.catalogo.domain.video.VideoId;
import com.fullcycle.admin.catalogo.domain.video.VideoMediaType;
import com.fullcycle.admin.catalogo.domain.video.VideoResource;
import com.fullcycle.admin.catalogo.infrastructure.services.StorageService;
import com.fullcycle.admin.catalogo.infrastructure.services.local.InMemoryStorageService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.ArrayList;

import static com.fullcycle.admin.catalogo.domain.Fixture.Videos.mediaType;
import static com.fullcycle.admin.catalogo.domain.Fixture.Videos.resource;

@IntegrationTest
class DefaultMediaResourceGatewayTest {

    @Autowired
    private MediaResourceGateway mediaResourceGateway;

    @Autowired
    private StorageService storageService;

    @BeforeEach
    public void setUp() {
        storageService().clear();
    }

    @Test
    public void testInjection() {
        Assertions.assertNotNull(mediaResourceGateway);
        Assertions.assertInstanceOf(DefaultMediaResourceGateway.class, mediaResourceGateway);

        Assertions.assertNotNull(storageService);
        Assertions.assertInstanceOf(InMemoryStorageService.class, storageService);
    }

    @Test
    public void givenValidResource_whenCallsStorageAudioVideo_shouldStoreIt() {
        // given
        final var expectedVideoId = VideoId.unique();
        final var expectedType = VideoMediaType.VIDEO;
        final var expectedResource = resource(expectedType);
        final var expectedLocation = "videoId-%s/%s".formatted(expectedVideoId.getValue(), expectedType.name().toLowerCase());
        final var expectedStatus = MediaStatus.PENDING;
        final var expectedEncodedLocation = "";

        // when
        final var actualMedia =
                this.mediaResourceGateway.storeAudioVideo(expectedVideoId, VideoResource.with(expectedType, expectedResource));

        // then
        Assertions.assertNotNull(actualMedia.id());
        Assertions.assertEquals(expectedLocation, actualMedia.rawLocation());
        Assertions.assertEquals(expectedResource.name(), actualMedia.name());
        Assertions.assertEquals(expectedResource.checksum(), actualMedia.checksum());
        Assertions.assertEquals(expectedStatus, actualMedia.status());
        Assertions.assertEquals(expectedEncodedLocation, actualMedia.encodedLocation());

        final var actualStored = storageService().storage().get(expectedLocation);

        Assertions.assertEquals(expectedResource, actualStored);
    }

    @Test
    public void givenValidResource_whenCallsStorageImage_shouldStoreIt() {
        // given
        final var expectedVideoId = VideoId.unique();
        final var expectedType = VideoMediaType.BANNER;
        final var expectedResource = resource(expectedType);
        final var expectedLocation = "videoId-%s/%s".formatted(expectedVideoId.getValue(), expectedType.name().toLowerCase());

        // when
        final var actualMedia =
                this.mediaResourceGateway.storeImage(expectedVideoId, VideoResource.with(expectedType, expectedResource));

        // then
        Assertions.assertNotNull(actualMedia.id());
        Assertions.assertEquals(expectedLocation, actualMedia.location());
        Assertions.assertEquals(expectedResource.name(), actualMedia.name());
        Assertions.assertEquals(expectedResource.checksum(), actualMedia.checksum());

        final var actualStored = storageService().storage().get(expectedLocation);

        Assertions.assertEquals(expectedResource, actualStored);
    }

    @Test
    public void givenValidVideoId_whenCallsGetResource_shouldReturnIt() {
        // given
        final var videoOne = VideoId.unique();
        final var expectedType = VideoMediaType.VIDEO;
        final var expectedResource = resource(expectedType);

        storageService().store("videoId-%s/%s".formatted(videoOne.getValue(), expectedType.name().toLowerCase()), expectedResource);
        storageService().store("videoId-%s/%s".formatted(videoOne.getValue(), VideoMediaType.TRAILER.name().toLowerCase()), resource(mediaType()));
        storageService().store("videoId-%s/%s".formatted(videoOne.getValue(), VideoMediaType.BANNER.name().toLowerCase()), resource(mediaType()));

        Assertions.assertEquals(3, storageService().storage().size());

        // when
        final var actualResult = this.mediaResourceGateway.getResource(videoOne, expectedType).get();

        // then
        Assertions.assertEquals(expectedResource, actualResult);
    }

    @Test
    public void givenInvalidType_whenCallsGetResource_shouldReturnEmpty() {
        // given
        final var videoOne = VideoId.unique();
        final var expectedType = VideoMediaType.THUMBNAIL;

        storageService().store("videoId-%s/%s".formatted(videoOne.getValue(), VideoMediaType.VIDEO.name().toLowerCase()), resource(mediaType()));
        storageService().store("videoId-%s/%s".formatted(videoOne.getValue(), VideoMediaType.TRAILER.name().toLowerCase()), resource(mediaType()));
        storageService().store("videoId-%s/%s".formatted(videoOne.getValue(), VideoMediaType.BANNER.name().toLowerCase()), resource(mediaType()));

        Assertions.assertEquals(3, storageService().storage().size());

        // when
        final var actualResult = this.mediaResourceGateway.getResource(videoOne, expectedType);

        // then
        Assertions.assertTrue(actualResult.isEmpty());
    }

    @Test
    public void givenValidVideoId_whenCallsClearResources_shouldDeleteAll() {
        // given
        final var videoOne = VideoId.unique();
        final var videoTwo = VideoId.unique();

        final var toBeDeleted = new ArrayList<String>();
        toBeDeleted.add("videoId-%s/%s".formatted(videoOne.getValue(), VideoMediaType.VIDEO.name().toLowerCase()));
        toBeDeleted.add("videoId-%s/%s".formatted(videoOne.getValue(), VideoMediaType.TRAILER.name().toLowerCase()));
        toBeDeleted.add("videoId-%s/%s".formatted(videoOne.getValue(), VideoMediaType.BANNER.name().toLowerCase()));

        final var expectedValues = new ArrayList<String>();
        expectedValues.add("videoId-%s/%s".formatted(videoTwo.getValue(), VideoMediaType.VIDEO.name().toLowerCase()));
        expectedValues.add("videoId-%s/%s".formatted(videoTwo.getValue(), VideoMediaType.BANNER.name().toLowerCase()));

        toBeDeleted.forEach(id -> storageService().store(id, resource(mediaType())));
        expectedValues.forEach(id -> storageService().store(id, resource(mediaType())));

        Assertions.assertEquals(5, storageService().storage().size());

        // when
        this.mediaResourceGateway.clearResources(videoOne);

        // then
        Assertions.assertEquals(2, storageService().storage().size());

        final var actualKeys = storageService().storage().keySet();

        Assertions.assertTrue(
                expectedValues.size() == actualKeys.size()
                        && actualKeys.containsAll(expectedValues)
        );
    }

    @Test
    public void givenPrefixOfExistingVideoId_whenCallsClearResources_shouldNotDeleteOtherVideos() {
        // given
        final var existingVideo = VideoId.from("abcdef123456");
        final var existingKey = "videoId-%s/%s".formatted(existingVideo.getValue(), VideoMediaType.VIDEO.name().toLowerCase());
        storageService().store(existingKey, resource(VideoMediaType.VIDEO));

        // when
        this.mediaResourceGateway.clearResources(VideoId.from("a"));

        // then
        Assertions.assertEquals(1, storageService().storage().size());
        Assertions.assertTrue(storageService().storage().containsKey(existingKey));
    }

    private InMemoryStorageService storageService() {
        return (InMemoryStorageService) storageService;
    }
}