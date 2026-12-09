package io.github.kschafer2.securedocumentplatform.integration.test;

import io.github.kschafer2.securedocumentplatform.application.ObjectStorage;
import io.github.kschafer2.securedocumentplatform.integration.ObjectStorageTestConfig;
import io.github.kschafer2.securedocumentplatform.persistence.SeaweedFsConfig;
import io.github.kschafer2.securedocumentplatform.persistence.SeaweedFsProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static io.github.kschafer2.securedocumentplatform.integration.TestObjectStorageOperations.cleanBucket;
import static io.github.kschafer2.securedocumentplatform.integration.TestObjectStorageOperations.getObjectBytes;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SeaweedFsConfig.class)
@Import(ObjectStorageTestConfig.class)
@ActiveProfiles("test")
public class ObjectStorageIntegrationTests {

    @Autowired
    ObjectStorage objectStorage;

    @Autowired
    S3Client s3Client;

    @Autowired
    SeaweedFsProperties properties;

    @AfterEach
    void clean() {
        cleanBucket(s3Client, properties.bucket());
    }

    @Test
    @DisplayName("Store document stores expected bytes with expected documentId key")
    void storeDocument() {
        UUID documentId = UUID.randomUUID();
        byte[] content = "file".getBytes(StandardCharsets.UTF_8);

        objectStorage.store(documentId, new ByteArrayInputStream(content), content.length);

        byte[] retrievedBytes = getObjectBytes(s3Client, properties.bucket(), documentId);

        assertThat(retrievedBytes).isEqualTo(content);
    }

}
