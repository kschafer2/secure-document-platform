package io.github.kschafer2.securedocumentplatform.integration;

import org.springframework.jdbc.core.simple.JdbcClient;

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
}
