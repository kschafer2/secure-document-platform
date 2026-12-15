package io.github.kschafer2.securedocumentplatform.application;

import io.github.kschafer2.securedocumentplatform.application.list.DocumentListing;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentMetadata;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentNotFoundException;
import io.github.kschafer2.securedocumentplatform.application.upload.*;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.DocumentFileReadException;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.DocumentNameConflictException;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.ObjectStorageException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DefaultDocumentServiceTest {

    public static final String OWNER_SUBJECT = "fred";
    public static final String FILE_NAME = "file.txt";
    public static final String CONTENT_TYPE = MediaType.TEXT_PLAIN_VALUE;
    public static final byte[] BYTES = "file".getBytes(StandardCharsets.UTF_8);
    public static final long FILE_SIZE = BYTES.length;

    @Mock
    DocumentValidator documentValidator;

    @Mock
    ContentTypeDetector contentTypeDetector;

    @Mock
    DocumentIdGenerator documentIdGenerator;

    @Mock
    DocumentRepository documentRepository;

    @Mock
    ObjectStorage objectStorage;

    @Mock
    UploadContent uploadContent;

    DefaultDocumentService documentService;

    @BeforeEach
    void init() {
        documentService = new DefaultDocumentService(
                documentValidator, contentTypeDetector, documentIdGenerator, documentRepository, objectStorage
        );
    }

    @Test
    void uploadSuccess() throws IOException {
        UUID expectedDocumentId = UUID.randomUUID();

        ArgumentCaptor<NewDocument> newDocumentCaptor = ArgumentCaptor.forClass(NewDocument.class);

        when(contentTypeDetector.detect(any())).thenReturn(CONTENT_TYPE);
        when(documentIdGenerator.generate()).thenReturn(expectedDocumentId);
        when(uploadContent.size()).thenReturn(FILE_SIZE);
        when(uploadContent.name()).thenReturn(FILE_NAME);

        when(uploadContent.openStream()).thenReturn(new ByteArrayInputStream(BYTES));

        doAnswer(invocation -> {
            InputStream inputStream = invocation.getArgument(1);
            assertThat(inputStream.readAllBytes()).isEqualTo(BYTES);
            return null;
        }).when(objectStorage).store(eq(expectedDocumentId), any(InputStream.class), eq((long) BYTES.length));

        UUID documentId = documentService.upload(OWNER_SUBJECT, uploadContent);

        verify(documentValidator).validateFileSize(FILE_SIZE);
        verify(documentValidator).validateFileName(FILE_NAME);
        verify(documentValidator).validateContentType(CONTENT_TYPE);
        verify(documentRepository).existsByOwnerSubjectAndFileName(OWNER_SUBJECT, FILE_NAME);
        verify(documentRepository).save(newDocumentCaptor.capture());
        verify(objectStorage).store(eq(expectedDocumentId), any(InputStream.class), eq(FILE_SIZE));

        NewDocument capturedNewDocument = newDocumentCaptor.getValue();

        Assertions.assertEquals(expectedDocumentId, capturedNewDocument.documentId());
        Assertions.assertEquals(FILE_NAME, capturedNewDocument.fileName());
        Assertions.assertEquals(OWNER_SUBJECT, capturedNewDocument.ownerSubject());
        Assertions.assertEquals(CONTENT_TYPE, capturedNewDocument.contentType());
        Assertions.assertEquals(FILE_SIZE, capturedNewDocument.fileSizeBytes());
        Assertions.assertEquals(expectedDocumentId, documentId);
    }

    @Test
    void uploadDocumentFileReadException() throws IOException {

        when(uploadContent.openStream()).thenThrow(new IOException());

        Assertions.assertThrows(
                DocumentFileReadException.class,
                () -> documentService.upload(OWNER_SUBJECT, uploadContent)
        );

        verify(documentRepository, never()).save(any());
        verifyNoInteractions(objectStorage);
    }

    @Test
    void uploadSaveFailsNoObjectStorageInteraction() throws IOException {
        RuntimeException oops = new RuntimeException("oops");

        when(contentTypeDetector.detect(any())).thenReturn(CONTENT_TYPE);
        when(uploadContent.openStream()).thenReturn(new ByteArrayInputStream(BYTES));
        when(uploadContent.name()).thenReturn(FILE_NAME);
        when(documentRepository.existsByOwnerSubjectAndFileName(OWNER_SUBJECT, FILE_NAME)).thenReturn(false);
        doThrow(oops).when(documentRepository).save(any());

        RuntimeException thrown = Assertions.assertThrows(
                RuntimeException.class,
                () -> documentService.upload(OWNER_SUBJECT, uploadContent)
        );

        assertThat(thrown).isEqualTo(oops);
        verify(documentRepository).save(any());
        verifyNoInteractions(objectStorage);
    }

    @Test
    void uploadDocumentDocumentNameConflictException() throws IOException {
        when(contentTypeDetector.detect(any())).thenReturn(CONTENT_TYPE);
        when(uploadContent.openStream()).thenReturn(new ByteArrayInputStream(BYTES));
        when(uploadContent.name()).thenReturn(FILE_NAME);
        when(documentRepository.existsByOwnerSubjectAndFileName(OWNER_SUBJECT, FILE_NAME)).thenReturn(true);

        Assertions.assertThrows(
                DocumentNameConflictException.class,
                () -> documentService.upload(OWNER_SUBJECT, uploadContent)
        );

        verify(documentIdGenerator, never()).generate();
        verify(documentRepository, never()).save(any());
        verifyNoInteractions(objectStorage);
    }

    @Test
    void uploadSecondReadDocumentFileReadException() throws IOException {
        UUID expectedDocumentId = UUID.randomUUID();

        when(contentTypeDetector.detect(any())).thenReturn(CONTENT_TYPE);
        when(documentIdGenerator.generate()).thenReturn(expectedDocumentId);
        when(uploadContent.openStream()).thenReturn(new ByteArrayInputStream(BYTES))
                .thenThrow(new IOException());

        Assertions.assertThrows(
                DocumentFileReadException.class,
                () -> documentService.upload(OWNER_SUBJECT, uploadContent)
        );

        verify(documentRepository).save(any(NewDocument.class));
        verify(documentRepository).deleteByDocumentIdAndOwnerSubject(expectedDocumentId, OWNER_SUBJECT);
        verifyNoInteractions(objectStorage);
    }

    @Test
    void uploadObjectStorageException() throws IOException {
        UUID expectedDocumentId = UUID.randomUUID();

        when(contentTypeDetector.detect(any())).thenReturn(CONTENT_TYPE);
        when(documentIdGenerator.generate()).thenReturn(expectedDocumentId);
        when(uploadContent.openStream())
                .thenReturn(new ByteArrayInputStream(BYTES));
        doThrow(new ObjectStorageException("oops", new RuntimeException()))
                .when(objectStorage).store(any(), any(), anyLong());

        Assertions.assertThrows(
                ObjectStorageException.class,
                () -> documentService.upload(OWNER_SUBJECT, uploadContent)
        );

        verify(documentRepository).save(any(NewDocument.class));
        verify(documentRepository).deleteByDocumentIdAndOwnerSubject(expectedDocumentId, OWNER_SUBJECT);
    }

    @Test
    void uploadObjectStorageExceptionAndDocumentRepositoryDeleteFailure() throws IOException {
        UUID expectedDocumentId = UUID.randomUUID();
        RuntimeException suppressedException = new RuntimeException();

        when(contentTypeDetector.detect(any())).thenReturn(CONTENT_TYPE);
        when(documentIdGenerator.generate()).thenReturn(expectedDocumentId);
        when(uploadContent.openStream())
                .thenReturn(new ByteArrayInputStream(BYTES));
        doThrow(new ObjectStorageException("oops", new RuntimeException()))
                .when(objectStorage).store(any(), any(), anyLong());
        doThrow(suppressedException).when(documentRepository).deleteByDocumentIdAndOwnerSubject(any(), any());

        ObjectStorageException objectStorageException = Assertions.assertThrows(
                ObjectStorageException.class,
                () -> documentService.upload(OWNER_SUBJECT, uploadContent)
        );

        assertThat(objectStorageException.getSuppressed()).containsExactly(suppressedException);
    }

    @Test
    void listDocuments() {
        String ownerSubject = "burt";

        List<DocumentListing> documentListings = List.of(
                new DocumentListing(
                        UUID.randomUUID(),
                        "file",
                        8L,
                        "text/plain",
                        OffsetDateTime.now()
                )
        );

        when(documentRepository.findAllByOwnerSubject(ownerSubject))
                .thenReturn(documentListings);

        List<DocumentListing> result = documentService.listDocuments(ownerSubject);

        Assertions.assertEquals(documentListings, result);
        verifyNoInteractions(objectStorage);
    }

    @Test
    void listDocumentsLookupFailure() {
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("oops");

        when(documentRepository.findAllByOwnerSubject("scooby"))
                .thenThrow(failure);

        DataAccessResourceFailureException thrown = Assertions.assertThrows(
                DataAccessResourceFailureException.class,
                () -> documentService.listDocuments("scooby")
        );

        assertThat(thrown).isSameAs(failure);
        verifyNoInteractions(objectStorage);
    }

    @Test
    void getDocument() {
        String ownerSubject = "burt";

        DocumentMetadata documentMetadata = new DocumentMetadata(
                UUID.randomUUID(),
                "file",
                8L,
                "text/plain",
                OffsetDateTime.now()
        );

        when(documentRepository.findByDocumentIdAndOwnerSubject(documentMetadata.documentId(), ownerSubject))
                .thenReturn(documentMetadata);

        DocumentMetadata result = documentService.getDocument(documentMetadata.documentId(), ownerSubject);

        Assertions.assertEquals(documentMetadata, result);
        verifyNoInteractions(objectStorage);
    }

    @Test
    void getDocumentNotFound() {
        UUID documentId = UUID.randomUUID();
        DocumentNotFoundException failure = new DocumentNotFoundException(documentId, "scooby", new RuntimeException());

        when(documentRepository.findByDocumentIdAndOwnerSubject(documentId, "scooby"))
                .thenThrow(failure);

        DocumentNotFoundException thrown = Assertions.assertThrows(
                DocumentNotFoundException.class,
                () -> documentService.getDocument(documentId, "scooby")
        );

        assertThat(thrown).isSameAs(failure);
        verifyNoInteractions(objectStorage);
    }

    @Test
    void getDocumentLookupFailure() {
        UUID documentId = UUID.randomUUID();
        DataAccessResourceFailureException failure = new DataAccessResourceFailureException("oops");

        when(documentRepository.findByDocumentIdAndOwnerSubject(documentId, "scooby"))
                .thenThrow(failure);

        DataAccessResourceFailureException thrown = Assertions.assertThrows(
                DataAccessResourceFailureException.class,
                () -> documentService.getDocument(documentId, "scooby")
        );

        assertThat(thrown).isSameAs(failure);
        verifyNoInteractions(objectStorage);
    }
}

