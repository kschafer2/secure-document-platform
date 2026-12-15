package io.github.kschafer2.securedocumentplatform.integration.test;

import io.github.kschafer2.securedocumentplatform.application.DocumentService;
import io.github.kschafer2.securedocumentplatform.application.list.DocumentListing;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentMetadata;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentNotFoundException;
import io.github.kschafer2.securedocumentplatform.application.upload.UploadContent;
import io.github.kschafer2.securedocumentplatform.integration.*;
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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static io.github.kschafer2.securedocumentplatform.integration.TestDocumentRepositoryOperations.cleanTable;
import static io.github.kschafer2.securedocumentplatform.integration.TestDocumentRepositoryOperations.selectDocumentById;
import static io.github.kschafer2.securedocumentplatform.integration.TestObjectStorageOperations.cleanBucket;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

@SpringBootTest
@Import({DocumentRepositoryTestConfig.class, ObjectStorageTestConfig.class})
@ActiveProfiles("test")
class DocumentServiceIntegrationTests {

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
        UUID documentId = documentService.upload(ownerSubject, content);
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
		Assertions.assertEquals(ownerSubject, documentRow.ownerSubject());
		Assertions.assertEquals(content.name(), documentRow.fileName());
		Assertions.assertEquals(content.size(), documentRow.fileSizeBytes());
		Assertions.assertEquals("text/plain", documentRow.contentType());
		Assertions.assertNotNull(documentRow.uploadedAt());
		assertThat(expectedBytes).isEqualTo(retrievedBytes);
	}

	@Test
	void listDocumentsForOwner() {
		OffsetDateTime retrieveFirst = OffsetDateTime.parse("2026-12-11T10:00:00Z");
		OffsetDateTime retrieveSecond = retrieveFirst.minusMinutes(1);
		UUID tieBreakLoser = UUID.fromString("00000000-0000-4000-8000-000000000001");
		UUID tieBreakWinner = UUID.fromString("00000000-0000-4000-8000-000000000002");

		DocumentRow document1 = new DocumentRow(
				tieBreakLoser,
				"scooby",
				"file1",
				14L,
				"text/plain",
				retrieveFirst
		);
		DocumentRow document2 = new DocumentRow(
				tieBreakWinner,
				"scooby",
				"file2",
				15L,
				"application/pdf",
				retrieveFirst
		);
		DocumentRow document3 = new DocumentRow(
				UUID.randomUUID(),
				"scooby",
				"file3",
				16L,
				"image/jpeg",
				retrieveSecond
		);
		DocumentRow document4 = new DocumentRow(
				UUID.randomUUID(),
				"shaggy",
				"file4",
				16L,
				"text/plain",
				OffsetDateTime.now()
		);
		int inserted = TestDocumentRepositoryOperations.insertDocuments(
				jdbcClient, document1, document2, document3, document4
		);
		Assertions.assertEquals(4, inserted);

		List<DocumentListing> documentListings = documentService.listDocuments("scooby");

		Assertions.assertEquals(3, documentListings.size());
		Assertions.assertEquals(document2.documentId(), documentListings.getFirst().documentId());
		Assertions.assertEquals(document2.fileName(), documentListings.getFirst().fileName());
		Assertions.assertEquals(document2.fileSizeBytes(), documentListings.getFirst().fileSizeBytes());
		Assertions.assertEquals(document2.contentType(), documentListings.getFirst().contentType());
		Assertions.assertEquals(document2.uploadedAt(), documentListings.getFirst().uploadedAt());
		Assertions.assertEquals(document1.documentId(), documentListings.get(1).documentId());
		Assertions.assertEquals(document1.fileName(), documentListings.get(1).fileName());
		Assertions.assertEquals(document1.fileSizeBytes(), documentListings.get(1).fileSizeBytes());
		Assertions.assertEquals(document1.contentType(), documentListings.get(1).contentType());
		Assertions.assertEquals(document1.uploadedAt(), documentListings.get(1).uploadedAt());
		Assertions.assertEquals(document3.documentId(), documentListings.get(2).documentId());
		Assertions.assertEquals(document3.fileName(), documentListings.get(2).fileName());
		Assertions.assertEquals(document3.fileSizeBytes(), documentListings.get(2).fileSizeBytes());
		Assertions.assertEquals(document3.contentType(), documentListings.get(2).contentType());
		Assertions.assertEquals(document3.uploadedAt(), documentListings.get(2).uploadedAt());
	}

	@Test
	void listDocumentsForOwnerWithoutDocuments() {
		int inserted = TestDocumentRepositoryOperations.insertDocuments(
				jdbcClient,
				new DocumentRow(
						UUID.randomUUID(),
						"scooby",
						"file1",
						14L,
						"text/plain",
						OffsetDateTime.now()
				)
		);
		Assertions.assertEquals(1, inserted);

		List<DocumentListing> santasList = documentService.listDocuments("santa");

		Assertions.assertTrue(santasList.isEmpty());
	}

	@Test
	void getDocumentSuccess() {
		DocumentRow documentRow = new DocumentRow(
				UUID.randomUUID(),
				"scooby",
				"file1",
				14L,
				"text/plain",
				OffsetDateTime.parse("2026-12-15T10:00:00Z")
		);
		int inserted = TestDocumentRepositoryOperations.insertDocuments(jdbcClient, documentRow);

		Assertions.assertEquals(1, inserted);

		DocumentMetadata result = documentService.getDocument(documentRow.documentId(), "scooby");

		Assertions.assertEquals(documentRow.documentId(), result.documentId());
		Assertions.assertEquals(documentRow.fileName(), result.fileName());
		Assertions.assertEquals(documentRow.fileSizeBytes(), result.fileSizeBytes());
		Assertions.assertEquals(documentRow.contentType(), result.contentType());
		Assertions.assertEquals(documentRow.uploadedAt(), result.uploadedAt());
	}

	@Test
	void getDocumentWrongOwner() {
		DocumentRow documentRow = new DocumentRow(
				UUID.randomUUID(),
				"scooby",
				"file1",
				14L,
				"text/plain",
				OffsetDateTime.now()
		);
		int inserted = TestDocumentRepositoryOperations.insertDocuments(jdbcClient, documentRow);

		Assertions.assertEquals(1, inserted);

		Assertions.assertThrows(
				DocumentNotFoundException.class,
				() -> documentService.getDocument(documentRow.documentId(), "shaggy")
		);
	}

	@Test
	void getDocumentNonExistentDocument() {
		DocumentRow documentRow = new DocumentRow(
				UUID.randomUUID(),
				"scooby",
				"file1",
				14L,
				"text/plain",
				OffsetDateTime.now()
		);
		int inserted = TestDocumentRepositoryOperations.insertDocuments(jdbcClient, documentRow);

		Assertions.assertEquals(1, inserted);

		Assertions.assertThrows(
				DocumentNotFoundException.class,
				() -> documentService.getDocument(UUID.randomUUID(), "scooby")
		);
	}
}
