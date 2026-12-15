package io.github.kschafer2.securedocumentplatform.web.error;

import io.github.kschafer2.securedocumentplatform.application.DocumentService;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentNotFoundException;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.*;
import io.github.kschafer2.securedocumentplatform.security.SecurityConfig;
import io.github.kschafer2.securedocumentplatform.web.controller.DocumentController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DocumentController.class)
@Import(SecurityConfig.class)
class ApiExceptionHandlerTest {

    @MockitoBean
    JwtDecoder jwtDecoder;

    @MockitoBean
    DocumentService documentService;

    @Autowired
    MockMvc mockMvc;

    @Test
    void handleDocumentNameConflict() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        String ownerSubject = "scrooge";
        String documentName = file.getOriginalFilename();

        when(documentService.upload(any(), any()))
                .thenThrow(new DocumentNameConflictException(ownerSubject, documentName));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt().jwt(jwt -> jwt.subject(ownerSubject)))
                )
                .andExpect(
                        status().is(409)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(409)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("DOCUMENT_NAME_CONFLICT")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("A document with this filename already exists.")
                );
    }

    @Test
    void handleEmptyFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        when(documentService.upload(any(), any()))
                .thenThrow(new EmptyFileException("oops"));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt())
                )
                .andExpect(
                        status().is(400)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(400)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("EMPTY_FILE")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("The document file is empty.")
                );
    }

    @Test
    void handleOversizedFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        when(documentService.upload(any(), any()))
                .thenThrow(new TooLargeFileException("oops"));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt())
                )
                .andExpect(
                        status().is(413)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(413)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("FILE_TOO_LARGE")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("The document file is too large.")
                );
    }

    @Test
    void handleUnsupportedFileContentType() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        when(documentService.upload(any(), any()))
                .thenThrow(new UnsupportedFileContentTypeException("oops"));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt())
                )
                .andExpect(
                        status().is(415)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(415)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("UNSUPPORTED_FILE_TYPE")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("File content type is not supported.")
                );
    }

    @Test
    void handleInvalidDocumentFileName() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        when(documentService.upload(any(), any()))
                .thenThrow(new InvalidDocumentFileNameException("oops"));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt())
                )
                .andExpect(
                        status().is(400)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(400)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("INVALID_FILE_NAME")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("The given filename is invalid.")
                );
    }

    @Test
    void handleDocumentNotFound() throws Exception {
        UUID documentId = UUID.randomUUID();

        when(documentService.getDocument(any(), any()))
                .thenThrow(new DocumentNotFoundException(
                        documentId,
                        "scooby",
                        new EmptyResultDataAccessException(1)
                ));

        mockMvc.perform(
                get("/documents/" + documentId)
                .with(jwt().jwt(jwt -> jwt.subject("scooby")))
        )
                .andExpect(
                        status().is(404)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(404)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("DOCUMENT_NOT_FOUND")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("The requested document could not be found.")
                );
    }

    @Test
    void handleContentTypeDetectionFailure() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        when(documentService.upload(any(), any()))
                .thenThrow(new ContentTypeDetectionException("oops", new IOException("whoa")));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt())
                )
                .andExpect(
                        status().is(500)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(500)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("CONTENT_TYPE_DETECTION_FAILURE")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("Failed to detect file content type.")
                );
    }

    @Test
    void handleDocumentFileReadFailure() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        when(documentService.upload(any(), any()))
                .thenThrow(new DocumentFileReadException("oops", new IOException("whoa")));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt())
                )
                .andExpect(
                        status().is(500)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(500)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("FILE_READ_FAILURE")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("Failed to read file content.")
                );
    }

    @Test
    void handleObjectStorageFailure() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        when(documentService.upload(any(), any()))
                .thenThrow(new ObjectStorageException("oops", new IOException("whoa")));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt())
                )
                .andExpect(
                        status().is(503)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(503)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("OBJECT_STORAGE_UNAVAILABLE")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("Object storage is unavailable.")
                );
    }

    @Test
    void handleUnexpectedError() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        when(documentService.upload(any(), any()))
                .thenThrow(new RuntimeException("oops"));

        mockMvc.perform(
                        multipart("/documents")
                                .file(file)
                                .with(jwt())
                )
                .andExpect(
                        status().is(500)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(500)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("SYSTEM_ERROR")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("An unexpected error occurred.")
                );
    }

    @Test
    void handleDatabaseConnectionFailureListDocuments() throws Exception {
        when(documentService.listDocuments(any()))
                .thenThrow(new DataAccessResourceFailureException("oops!"));

        mockMvc.perform(get("/documents").with(jwt()))
                .andExpect(
                        status().is(500)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(500)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("SYSTEM_ERROR")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("An unexpected error occurred.")
                );
    }

    @Test
    void handleDatabaseConnectionFailureGetDocumentMetadata() throws Exception {
        when(documentService.getDocument(any(), any()))
                .thenThrow(new DataAccessResourceFailureException("oops!"));

        mockMvc.perform(get("/documents/" + UUID.randomUUID())
                        .with(jwt()))
                .andExpect(
                        status().is(500)
                )
                .andExpect(
                        content().contentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE)
                )
                .andExpect(
                        jsonPath("$.status")
                                .value(500)
                )
                .andExpect(
                        jsonPath("$.code")
                                .value("SYSTEM_ERROR")
                )
                .andExpect(
                        jsonPath("$.detail")
                                .value("An unexpected error occurred.")
                );
    }
}