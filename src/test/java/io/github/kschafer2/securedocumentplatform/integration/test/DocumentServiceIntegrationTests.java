package io.github.kschafer2.securedocumentplatform.integration.test;

import io.github.kschafer2.securedocumentplatform.application.DocumentService;
import io.github.kschafer2.securedocumentplatform.application.upload.UploadContent;
import io.github.kschafer2.securedocumentplatform.integration.DocumentRepositoryTestConfig;
import io.github.kschafer2.securedocumentplatform.integration.DocumentRow;
import io.github.kschafer2.securedocumentplatform.integration.ObjectStorageTestConfig;
import io.github.kschafer2.securedocumentplatform.integration.TestObjectStorageOperations;
import io.github.kschafer2.securedocumentplatform.persistence.SeaweedFsProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

import static io.github.kschafer2.securedocumentplatform.integration.TestDocumentRepositoryOperations.cleanTable;
import static io.github.kschafer2.securedocumentplatform.integration.TestDocumentRepositoryOperations.selectDocumentById;
import static io.github.kschafer2.securedocumentplatform.integration.TestObjectStorageOperations.cleanBucket;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

@SpringBootTest
@Import({DocumentRepositoryTestConfig.class, ObjectStorageTestConfig.class})
@ActiveProfiles("test")
class DocumentServiceIntegrationTests {

	private static final String OWNER_SUBJECT = "barney";

    @Autowired
	DocumentService documentService;

	@Autowired
	JdbcClient jdbcClient;

	@Autowired
	S3Client s3Client;

	@Autowired
	SeaweedFsProperties seaweedFsProperties;

	@AfterEach
	void clean() {
		cleanTable(jdbcClient);
		cleanBucket(s3Client, seaweedFsProperties.bucket());
	}

	@Test
	@DisplayName("Upload successfully uploads a document")
	void documentUploadSuccess() {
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
        UUID documentId = documentService.upload(OWNER_SUBJECT, content);
		DocumentRow documentRow = selectDocumentById(jdbcClient, documentId);
		byte[] expectedBytes;

        try(InputStream stream = content.openStream()) {
			expectedBytes = stream.readAllBytes();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        byte[] retrievedBytes = 
				TestObjectStorageOperations.getObjectBytes(s3Client, seaweedFsProperties.bucket(), documentId);

		Assertions.assertEquals(documentId, documentRow.documentId());
		Assertions.assertEquals(OWNER_SUBJECT, documentRow.ownerSubject());
		Assertions.assertEquals(content.name(), documentRow.fileName());
		Assertions.assertEquals(content.size(), documentRow.fileSizeBytes());
		Assertions.assertEquals("text/plain", documentRow.contentType());
		Assertions.assertNotNull(documentRow.uploadedAt());
		assertThat(expectedBytes).isEqualTo(retrievedBytes);
	}
}
