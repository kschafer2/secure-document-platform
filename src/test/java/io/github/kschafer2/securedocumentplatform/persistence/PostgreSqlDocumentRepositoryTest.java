package io.github.kschafer2.securedocumentplatform.persistence;

import io.github.kschafer2.securedocumentplatform.application.list.DocumentListing;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentMetadata;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentNotFoundException;
import io.github.kschafer2.securedocumentplatform.application.upload.NewDocument;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.DocumentNameConflictException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PostgreSqlDocumentRepositoryTest {

    @Mock
    JdbcClient jdbcClient;

    @Mock
    JdbcClient.StatementSpec statementSpec;

    @Mock
    JdbcClient.MappedQuerySpec<Boolean> booleanMappedQuerySpec;

    @Mock
    JdbcClient.MappedQuerySpec<DocumentListing> documentListingMappedQuerySpec;

    @Mock
    JdbcClient.MappedQuerySpec<DocumentMetadata> documentMetadataMappedQuerySpec;

    @Mock
    PSQLException psqlException;

    @Mock
    ServerErrorMessage serverErrorMessage;

    PostgreSqlDocumentRepository repository;

    @BeforeEach
    void init() {
        repository = new PostgreSqlDocumentRepository(jdbcClient);
    }

    @Test
    void save() {
        NewDocument document = new NewDocument(
                UUID.randomUUID(),
                "owner",
                "file.txt",
                "file".getBytes().length,
                "text/plain"
        );

        when(jdbcClient.sql(PostgreSqlDocumentRepository.SAVE_SQL)).thenReturn(statementSpec);
        when(statementSpec.paramSource(document)).thenReturn(statementSpec);
        when(statementSpec.update()).thenReturn(1);

        Assertions.assertDoesNotThrow(() -> repository.save(document));
        verify(statementSpec).update();
    }

    @Test
    void saveDocumentNameConflictException() {
        NewDocument document = new NewDocument(
                UUID.randomUUID(),
                "owner",
                "file.txt",
                "file".getBytes().length,
                "text/plain"
        );

        DuplicateKeyException duplicateKeyException = new DuplicateKeyException("duplicate", psqlException);

        when(jdbcClient.sql(PostgreSqlDocumentRepository.SAVE_SQL)).thenReturn(statementSpec);
        when(statementSpec.paramSource(document)).thenReturn(statementSpec);
        when(psqlException.getSQLState()).thenReturn(PSQLState.UNIQUE_VIOLATION.getState());
        when(psqlException.getServerErrorMessage()).thenReturn(serverErrorMessage);
        when(serverErrorMessage.getConstraint()).thenReturn(PostgreSqlDocumentRepository.DOCUMENT_NAME_CONSTRAINT);
        when(statementSpec.update()).thenThrow(duplicateKeyException);

        assertThrows(
                DocumentNameConflictException.class,
                () -> repository.save(document)
        );
    }

    @Test
    void saveOtherDuplicateKeyException() {
        NewDocument document = new NewDocument(
                UUID.randomUUID(),
                "owner",
                "file.txt",
                "file".getBytes().length,
                "text/plain"
        );

        DuplicateKeyException duplicateKeyException = new DuplicateKeyException("duplicate");

        when(jdbcClient.sql(PostgreSqlDocumentRepository.SAVE_SQL)).thenReturn(statementSpec);
        when(statementSpec.paramSource(document)).thenReturn(statementSpec);
        when(statementSpec.update()).thenThrow(duplicateKeyException);

        assertThrows(
                DuplicateKeyException.class,
                () -> repository.save(document)
        );
    }

    @Test
    void existsByOwnerSubjectAndFileName() {
        when(jdbcClient.sql(PostgreSqlDocumentRepository.EXISTS_BY_OWNER_SUBJECT_AND_FILE_NAME_SQL))
                .thenReturn(statementSpec);
        ArgumentCaptor<MapSqlParameterSource> captor = ArgumentCaptor.forClass(MapSqlParameterSource.class);
        when(statementSpec.paramSource(captor.capture())).thenReturn(statementSpec);
        when(statementSpec.query(Boolean.class)).thenReturn(booleanMappedQuerySpec);
        when(booleanMappedQuerySpec.single()).thenReturn(Boolean.TRUE);

        String ownerSubject = "scooby";
        String fileName = "doo";

        Assertions.assertDoesNotThrow(() -> repository.existsByOwnerSubjectAndFileName(ownerSubject, fileName));

        MapSqlParameterSource paramSource = captor.getValue();

        Assertions.assertEquals(ownerSubject, paramSource.getValue("ownerSubject"));
        Assertions.assertEquals(fileName, paramSource.getValue("fileName"));
    }

    @Test
    void deleteByDocumentIdAndOwnerSubject() {
        when(jdbcClient.sql(PostgreSqlDocumentRepository.DELETE_BY_DOCUMENT_ID_AND_OWNER_SUBJECT_SQL))
                .thenReturn(statementSpec);
        ArgumentCaptor<MapSqlParameterSource> captor = ArgumentCaptor.forClass(MapSqlParameterSource.class);
        when(statementSpec.paramSource(captor.capture())).thenReturn(statementSpec);
        when(statementSpec.update()).thenReturn(1);

        UUID documentId = UUID.randomUUID();
        String ownerSubject = "scooby";

        Assertions.assertDoesNotThrow(() -> repository.deleteByDocumentIdAndOwnerSubject(documentId, ownerSubject));

        MapSqlParameterSource paramSource = captor.getValue();

        Assertions.assertEquals(documentId, paramSource.getValue("documentId"));
        Assertions.assertEquals(ownerSubject, paramSource.getValue("ownerSubject"));
    }

    @Test
    void findAllByOwnerSubject() {
        List<DocumentListing> documentListings = List.of(
                new DocumentListing(
                        UUID.randomUUID(),
                        "file",
                        12L,
                        "text/plain",
                        OffsetDateTime.now())
        );

        when(jdbcClient.sql(PostgreSqlDocumentRepository.FIND_ALL_BY_OWNER_SUBJECT_SQL))
                .thenReturn(statementSpec);
        ArgumentCaptor<MapSqlParameterSource> captor = ArgumentCaptor.forClass(MapSqlParameterSource.class);
        when(statementSpec.paramSource(captor.capture())).thenReturn(statementSpec);
        when(statementSpec.query(DocumentListing.class)).thenReturn(documentListingMappedQuerySpec);
        when(documentListingMappedQuerySpec.list()).thenReturn(documentListings);

        List<DocumentListing> result = repository.findAllByOwnerSubject("scooby");

        MapSqlParameterSource paramSource = captor.getValue();

        Assertions.assertEquals("scooby", paramSource.getValue("ownerSubject"));
        Assertions.assertEquals(result, documentListings);
    }

    @Test
    void findByDocumentIdAndOwnerSubject() {
        DocumentMetadata documentMetadata = new DocumentMetadata(UUID.randomUUID(), "file", 12L, "text/plain", OffsetDateTime.now());

        when(jdbcClient.sql(PostgreSqlDocumentRepository.FIND_BY_DOCUMENT_ID_AND_OWNER_SUBJECT_SQL))
                .thenReturn(statementSpec);
        ArgumentCaptor<MapSqlParameterSource> captor = ArgumentCaptor.forClass(MapSqlParameterSource.class);
        when(statementSpec.paramSource(captor.capture())).thenReturn(statementSpec);
        when(statementSpec.query(DocumentMetadata.class)).thenReturn(documentMetadataMappedQuerySpec);
        when(documentMetadataMappedQuerySpec.single()).thenReturn(documentMetadata);

        DocumentMetadata result = repository.findByDocumentIdAndOwnerSubject(documentMetadata.documentId(), "scooby");

        MapSqlParameterSource paramSource = captor.getValue();

        Assertions.assertEquals("scooby", paramSource.getValue("ownerSubject"));
        Assertions.assertEquals(documentMetadata.documentId(), paramSource.getValue("documentId"));
        Assertions.assertEquals(result, documentMetadata);
    }

    @Test
    void findByDocumentIdAndOwnerSubjectNotFound() {
        DocumentMetadata documentMetadata = new DocumentMetadata(UUID.randomUUID(), "file", 12L, "text/plain", OffsetDateTime.now());

        when(jdbcClient.sql(PostgreSqlDocumentRepository.FIND_BY_DOCUMENT_ID_AND_OWNER_SUBJECT_SQL))
                .thenReturn(statementSpec);
        when(statementSpec.paramSource(any())).thenReturn(statementSpec);
        when(statementSpec.query(DocumentMetadata.class)).thenReturn(documentMetadataMappedQuerySpec);
        when(documentMetadataMappedQuerySpec.single()).thenThrow(new EmptyResultDataAccessException("oops", 1));

        Assertions.assertThrows(
                DocumentNotFoundException.class,
                () -> repository.findByDocumentIdAndOwnerSubject(documentMetadata.documentId(), "scooby")
        );
    }
}