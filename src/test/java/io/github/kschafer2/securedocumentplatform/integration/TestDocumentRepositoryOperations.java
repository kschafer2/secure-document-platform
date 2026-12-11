package io.github.kschafer2.securedocumentplatform.integration;

import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.Arrays;
import java.util.UUID;

public class TestDocumentRepositoryOperations {

    public static void cleanTable(JdbcClient jdbcClient) {
        jdbcClient.sql("TRUNCATE TABLE document;").update();
    }

    public static DocumentRow selectDocumentById(JdbcClient jdbcClient, UUID documentId) {
        return jdbcClient.sql("SELECT * FROM document WHERE document_id = :documentId;")
                .param("documentId", documentId)
                .query(DocumentRow.class)
                .single();
    }

    public static int insertDocuments(JdbcClient jdbcClient, DocumentRow... documentRows) {
        return Arrays.stream(documentRows).map(documentRow ->
                jdbcClient.sql("""
                    INSERT INTO
                      DOCUMENT (
                        document_id,
                        owner_subject,
                        file_name,
                        file_size_bytes,
                        content_type,
                        uploaded_at
                      )
                    VALUES
                      (
                    :documentId,
                    :ownerSubject,
                    :fileName,
                    :fileSizeBytes,
                    :contentType,
                    :uploadedAt
                      );
                """)
                .param("documentId", documentRow.documentId())
                .param("fileName", documentRow.fileName())
                .param("fileSizeBytes", documentRow.fileSizeBytes())
                .param("ownerSubject", documentRow.ownerSubject())
                .param("contentType", documentRow.contentType())
                .param("uploadedAt", documentRow.uploadedAt())
                .update()
        )
                .mapToInt(Integer::intValue)
                .sum();
    }
}
