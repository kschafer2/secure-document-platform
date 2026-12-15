package io.github.kschafer2.securedocumentplatform.integration.test;

import io.github.kschafer2.securedocumentplatform.integration.DocumentRepositoryTestConfig;
import io.github.kschafer2.securedocumentplatform.integration.DocumentRow;
import io.github.kschafer2.securedocumentplatform.integration.ObjectStorageTestConfig;
import io.github.kschafer2.securedocumentplatform.integration.TestDocumentRepositoryOperations;
import io.github.kschafer2.securedocumentplatform.persistence.SeaweedFsProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import software.amazon.awssdk.services.s3.S3Client;

import java.time.OffsetDateTime;
import java.util.UUID;

import static io.github.kschafer2.securedocumentplatform.integration.TestDocumentRepositoryOperations.cleanTable;
import static io.github.kschafer2.securedocumentplatform.integration.TestDocumentRepositoryOperations.selectDocumentById;
import static io.github.kschafer2.securedocumentplatform.integration.TestObjectStorageOperations.cleanBucket;
import static io.github.kschafer2.securedocumentplatform.integration.TestObjectStorageOperations.getObjectBytes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ObjectStorageTestConfig.class, DocumentRepositoryTestConfig.class})
@ActiveProfiles("test")
public class DocumentHttpIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbcClient;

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
    @DisplayName("Document uploads with full application context")
    void documentUpload() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        MvcResult result = mockMvc.perform(multipart("/documents").file(file)
                        .with(jwt()))
                .andExpect(status().isCreated()).andReturn();

        String location = result.getResponse().getHeader(HttpHeaders.LOCATION);

        Assertions.assertNotNull(location);

        UUID documentId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));

        DocumentRow documentRow = selectDocumentById(jdbcClient, documentId);
        byte[] retrievedBytes = getObjectBytes(s3Client, seaweedFsProperties.bucket(), documentId);

        Assertions.assertEquals(documentId, documentRow.documentId());
        assertThat(retrievedBytes).isEqualTo(file.getBytes());
    }

    @Test
    void listDocuments() throws Exception {
        DocumentRow document1 = new DocumentRow(
                UUID.randomUUID(),
                "owner1",
                "file1",
                14L,
                "text/plain",
                OffsetDateTime.now()
        );
        DocumentRow document2 = new DocumentRow(
                UUID.randomUUID(),
                "owner2",
                "file2",
                14L,
                "text/plain",
                OffsetDateTime.now()
        );
        int inserted = TestDocumentRepositoryOperations.insertDocuments(jdbcClient, document1, document2);

        Assertions.assertEquals(2, inserted);

        mockMvc.perform(get("/documents")
                        .with(jwt().jwt(jwt -> jwt.subject("owner1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].documentId").value(document1.documentId().toString()));
    }

    @Test
    void documentMetadata() throws Exception {
        DocumentRow document1 = new DocumentRow(
                UUID.randomUUID(),
                "owner1",
                "file1",
                14L,
                "text/plain",
                OffsetDateTime.now()
        );
        DocumentRow document2 = new DocumentRow(
                UUID.randomUUID(),
                "owner2",
                "file2",
                14L,
                "text/plain",
                OffsetDateTime.now()
        );
        int inserted = TestDocumentRepositoryOperations.insertDocuments(jdbcClient, document1, document2);

        Assertions.assertEquals(2, inserted);

        mockMvc.perform(get("/documents/" + document1.documentId())
                        .with(jwt().jwt(jwt -> jwt.subject("owner1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentId").value(document1.documentId().toString()));
    }
}
