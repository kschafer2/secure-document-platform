package io.github.kschafer2.securedocumentplatform.persistence;

import io.github.kschafer2.securedocumentplatform.application.DocumentRepository;
import io.github.kschafer2.securedocumentplatform.application.list.DocumentListing;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentMetadata;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentNotFoundException;
import io.github.kschafer2.securedocumentplatform.application.upload.NewDocument;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.DocumentNameConflictException;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class PostgreSqlDocumentRepository implements DocumentRepository {

    public static final String SAVE_SQL = """
                    INSERT INTO
                      DOCUMENT (
                        document_id,
                        owner_subject,
                        file_name,
                        file_size_bytes,
                        content_type
                      )
                    VALUES
                      (
                    :documentId,
                    :ownerSubject,
                    :fileName,
                    :fileSizeBytes,
                    :contentType
                      );
            """;

    public static final String DELETE_BY_DOCUMENT_ID_AND_OWNER_SUBJECT_SQL = """
                    DELETE FROM document
                    WHERE
                      document_id = :documentId
                      AND owner_subject = :ownerSubject;
            """;

    public static final String EXISTS_BY_OWNER_SUBJECT_AND_FILE_NAME_SQL = """
                    SELECT
                      EXISTS (
                        SELECT
                          1
                        FROM
                          document
                        WHERE
                          owner_subject = :ownerSubject
                          AND file_name = :fileName
                      );
            """;

    public static final String FIND_ALL_BY_OWNER_SUBJECT_SQL = """
                    SELECT
                      document_id,
                      file_name,
                      file_size_bytes,
                      content_type,
                      uploaded_at
                    FROM
                      document
                    WHERE
                      owner_subject = :ownerSubject
                    ORDER BY
                      uploaded_at DESC,
                      document_id DESC;
            """;

    public static final String FIND_BY_DOCUMENT_ID_AND_OWNER_SUBJECT_SQL = """
                    SELECT
                      document_id,
                      file_name,
                      file_size_bytes,
                      content_type,
                      uploaded_at
                    FROM
                      document
                    WHERE
                      document_id = :documentId
                      AND owner_subject = :ownerSubject;
            """;

    public static final String DOCUMENT_NAME_CONSTRAINT = "uq_document_owner_subject_file_name";

    private final JdbcClient jdbcClient;

    public PostgreSqlDocumentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void save(NewDocument document) {
        try {
            jdbcClient.sql(SAVE_SQL)
                    .paramSource(document)
                    .update();
        } catch(DuplicateKeyException e) {
            Throwable cause = e.getMostSpecificCause();

            if(
                    cause instanceof PSQLException postgresException &&
                    PSQLState.UNIQUE_VIOLATION.getState().equals(postgresException.getSQLState()) && 
                    postgresException.getServerErrorMessage() != null &&
                    DOCUMENT_NAME_CONSTRAINT.equals(postgresException.getServerErrorMessage().getConstraint())
            ) {
                throw new DocumentNameConflictException(document.ownerSubject(), document.fileName(), e);
            }
            throw e;
        }
    }

    @Override
    public boolean existsByOwnerSubjectAndFileName(String ownerSubject, String fileName) {
        MapSqlParameterSource mapSqlParameterSource = new MapSqlParameterSource()
                .addValue("ownerSubject", ownerSubject)
                .addValue("fileName", fileName);

        return jdbcClient.sql(EXISTS_BY_OWNER_SUBJECT_AND_FILE_NAME_SQL)
                .paramSource(mapSqlParameterSource)
                .query(Boolean.class)
                .single();
    }

    @Override
    public void deleteByDocumentIdAndOwnerSubject(UUID documentId, String ownerSubject) {
        MapSqlParameterSource mapSqlParameterSource = new MapSqlParameterSource()
                .addValue("documentId", documentId)
                .addValue("ownerSubject", ownerSubject);

        jdbcClient.sql(DELETE_BY_DOCUMENT_ID_AND_OWNER_SUBJECT_SQL)
                .paramSource(mapSqlParameterSource)
                .update();
    }

    @Override
    public List<DocumentListing> findAllByOwnerSubject(String ownerSubject) {
        MapSqlParameterSource mapSqlParameterSource = new MapSqlParameterSource()
                .addValue("ownerSubject", ownerSubject);

        return jdbcClient.sql(FIND_ALL_BY_OWNER_SUBJECT_SQL)
                .paramSource(mapSqlParameterSource)
                .query(DocumentListing.class)
                .list();
    }

    @Override
    public DocumentMetadata findByDocumentIdAndOwnerSubject(UUID documentId, String ownerSubject) {
        MapSqlParameterSource mapSqlParameterSource = new MapSqlParameterSource()
                .addValue("documentId", documentId)
                .addValue("ownerSubject", ownerSubject);

        try{
            return jdbcClient.sql(FIND_BY_DOCUMENT_ID_AND_OWNER_SUBJECT_SQL)
                    .paramSource(mapSqlParameterSource)
                    .query(DocumentMetadata.class)
                    .single();
        } catch (EmptyResultDataAccessException e) {
            throw new DocumentNotFoundException(documentId, ownerSubject, e);
        }
    }
}
