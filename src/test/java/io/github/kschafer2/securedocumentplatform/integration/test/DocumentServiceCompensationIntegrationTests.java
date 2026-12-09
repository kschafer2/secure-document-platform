package io.github.kschafer2.securedocumentplatform.integration.test;

import io.github.kschafer2.securedocumentplatform.application.DocumentService;
import io.github.kschafer2.securedocumentplatform.application.upload.UploadContent;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.ObjectStorageException;
import io.github.kschafer2.securedocumentplatform.integration.DocumentRepositoryTestConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import static io.github.kschafer2.securedocumentplatform.integration.TestDocumentRepositoryOperations.cleanTable;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@Import(DocumentRepositoryTestConfig.class)
@ActiveProfiles("test")
public class DocumentServiceCompensationIntegrationTests {

    @Autowired
    DocumentService documentService;

    @Autowired
    JdbcClient jdbcClient;

    @MockitoBean
    S3Client s3Client;

    @AfterEach
    void clean() {
        cleanTable(jdbcClient);
    }

    @Test
    @DisplayName("Upload removes metadata when object storage fails")
    void uploadRemovesMetadataWhenObjectStorageFails() {
        String ownerSubject = "barney";

        UploadContent content = new UploadContent() {

            final byte[] bytes = "file".getBytes();

            @Override
            public String name() {
                return "file.txt";
            }

            @Override
            public long size() {
                return bytes.length;
            }

            @Override
            public InputStream openStream() {
                return new ByteArrayInputStream(bytes);
            }
        };

        SdkClientException exception = SdkClientException.builder().message("oops").build();

        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenAnswer(invocation -> {
                    assertThat(countDocuments(ownerSubject)).isEqualTo(1);
                    throw exception;
                });

        ObjectStorageException thrown = Assertions.assertThrows(
                ObjectStorageException.class,
                () -> documentService.upload(ownerSubject, content)
        );

        assertThat(thrown.getCause()).isSameAs(exception);
        assertThat(countDocuments(ownerSubject)).isEqualTo(0);
    }

    private int countDocuments(String ownerSubject) {
        return jdbcClient.sql("SELECT COUNT(*) FROM document WHERE owner_subject = :ownerSubject;")
                .param("ownerSubject", ownerSubject)
                .query(Integer.class)
                .single();
    }
}
