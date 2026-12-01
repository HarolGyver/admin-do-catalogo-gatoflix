package com.fullcycle.admin.catalogo.infrastructure.services.impl;

import com.fullcycle.admin.catalogo.domain.Fixture;
import com.fullcycle.admin.catalogo.domain.UnitTest;
import com.fullcycle.admin.catalogo.domain.video.VideoMediaType;
import com.google.api.gax.paging.Page;
import com.google.cloud.storage.Blob;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class GCStorageServiceTest extends UnitTest {

    private GCStorageService target;
    private Storage storage;
    private final String bucket = "test-bucket";

    @BeforeEach
    public void setUp() {
        this.storage = mock(Storage.class);
        this.target = new GCStorageService(this.bucket, this.storage);
    }

    @Test
    public void givenValidResource_whenCallsStore_shouldStoreIt() {
        final var expectedResource = Fixture.Videos.resource(VideoMediaType.VIDEO);
        final var expectedId = expectedResource.name();

        final var blob = mockBlob(expectedId, expectedResource);
        doReturn(blob).when(storage).create(any(BlobInfo.class), any());

        this.target.store(expectedId, expectedResource);

        final var captor = ArgumentCaptor.forClass(BlobInfo.class);
        verify(storage).create(captor.capture(), eq(expectedResource.content()));

        final var actualBlob = captor.getValue();
        Assertions.assertEquals(this.bucket, actualBlob.getBlobId().getBucket());
        Assertions.assertEquals(expectedId, actualBlob.getBlobId().getName());
        Assertions.assertEquals(expectedResource.contentType(), actualBlob.getContentType());
    }

    @Test
    public void givenResource_whenCallsGet_shouldRetrieveIt() {
        final var expectedResource = Fixture.Videos.resource(VideoMediaType.THUMBNAIL);
        final var expectedId = expectedResource.name();

        final var blob = mockBlob(expectedId, expectedResource);
        doReturn(blob).when(storage).get(bucket, expectedId);

        final var actualContent = target.get(expectedId).orElseThrow();

        Assertions.assertEquals(expectedResource.checksum(), actualContent.checksum());
        Assertions.assertEquals(expectedResource.name(), actualContent.name());
        Assertions.assertEquals(expectedResource.contentType(), actualContent.contentType());
        Assertions.assertArrayEquals(expectedResource.content(), actualContent.content());
    }

    @Test
    public void givenPrefix_whenCallsList_shouldRetrieveAll() {
        final var video = Fixture.Videos.resource(VideoMediaType.VIDEO);
        final var banner = Fixture.Videos.resource(VideoMediaType.BANNER);

        final var expectedIds = List.of("videoId-1/video", "videoId-1/banner");
        final var page = mock(Page.class);
        final var blob1 = mockBlob("videoId-1/video", video);
        final var blob2 = mockBlob("videoId-1/banner", banner);

        doReturn(List.of(blob1, blob2)).when(page).iterateAll();
        doReturn(page).when(storage).list(eq(bucket), any());

        final var actualContent = target.list("videoId-1");

        Assertions.assertTrue(expectedIds.size() == actualContent.size() && expectedIds.containsAll(actualContent));
    }

    @Test
    public void givenNames_whenCallsDeleteAll_shouldDeleteBlobs() {
        final var expectedIds = List.of("video1", "video2");

        target.deleteAll(expectedIds);

        @SuppressWarnings("unchecked")
        final ArgumentCaptor<List<BlobId>> captor = ArgumentCaptor.forClass(List.class);
        verify(storage).delete(captor.capture());

        final var actualIds = captor.getValue().stream().map(BlobId::getName).toList();
        Assertions.assertEquals(expectedIds, actualIds);
    }

    private Blob mockBlob(final String name, final com.fullcycle.admin.catalogo.domain.resource.Resource resource) {
        final var blob = mock(Blob.class);
        Mockito.lenient().when(blob.getBlobId()).thenReturn(BlobId.of(bucket, name));
        Mockito.lenient().when(blob.getCrc32cToHexString()).thenReturn(resource.checksum());
        Mockito.lenient().when(blob.getContent()).thenReturn(resource.content());
        Mockito.lenient().when(blob.getContentType()).thenReturn(resource.contentType());
        Mockito.lenient().when(blob.getName()).thenReturn(name);
        return blob;
    }
}
