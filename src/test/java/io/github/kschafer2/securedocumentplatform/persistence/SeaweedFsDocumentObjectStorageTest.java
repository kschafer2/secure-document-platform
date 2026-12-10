package io.github.kschafer2.securedocumentplatform.persistence;

import io.github.kschafer2.securedocumentplatform.application.upload.exception.ObjectStorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.ByteArrayInputStream;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeaweedFsDocumentObjectStorageTest {

    @Mock
    S3Client s3Client;

    String bucket = "documents";

    byte[] bytes = "file".getBytes();

    SeaweedFsDocumentObjectStorage objectStorage;

    @BeforeEach
    void init() {
        objectStorage = new SeaweedFsDocumentObjectStorage(s3Client, bucket);
    }

    @Test
    void store() {
        UUID documentId = UUID.randomUUID();
        ArgumentCaptor<PutObjectRequest> requestCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        ArgumentCaptor<RequestBody> bodyCaptor = ArgumentCaptor.forClass(RequestBody.class);

        objectStorage.store(documentId, new ByteArrayInputStream(bytes), bytes.length);

        verify(s3Client).putObject(requestCaptor.capture(), bodyCaptor.capture());

        PutObjectRequest request = requestCaptor.getValue();
        RequestBody body = bodyCaptor.getValue();

        assertThat(request.bucket()).isEqualTo(bucket);
        assertThat(request.key()).isEqualTo(documentId.toString());
        assertThat(body.optionalContentLength()).contains((long) bytes.length);
    }

    @Test
    void storeTranslatesSdkExceptionToObjectStorageException() {
        UUID documentId = UUID.randomUUID();
        SdkException sdkException = SdkClientException.builder().message("S3 unavailable").build();

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenThrow(sdkException);

        ObjectStorageException thrown = assertThrows(
                ObjectStorageException.class,
                () -> objectStorage.store(documentId, new ByteArrayInputStream(bytes), bytes.length)
        );

        assertThat(thrown.getCause()).isSameAs(sdkException);
    }
}