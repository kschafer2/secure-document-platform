package io.github.kschafer2.securedocumentplatform.web.controller;

import io.github.kschafer2.securedocumentplatform.application.DocumentService;
import io.github.kschafer2.securedocumentplatform.application.list.DocumentListing;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentMetadata;
import io.github.kschafer2.securedocumentplatform.application.upload.UploadContent;
import io.github.kschafer2.securedocumentplatform.security.SecurityConfig;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DocumentController.class)
@Import(SecurityConfig.class)
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private DocumentService documentService;

    @Test
    void uploadDocument() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "file.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "file".getBytes()
        );

        UUID documentId = UUID.randomUUID();
        String uuidPattern = Pattern.compile("[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$").pattern();

        ArgumentCaptor<UploadContent> contentCaptor = ArgumentCaptor.forClass(UploadContent.class);

        when(documentService.upload(any(), any()))
                .thenReturn(documentId);

        mockMvc.perform(multipart("/documents")
                        .file(file)
                        .with(jwt().jwt(jwt -> jwt.subject("scooby")))
                )
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, matchesPattern("^/documents/" + uuidPattern)))
                .andExpect(header().string(HttpHeaders.LOCATION, "/documents/" + documentId))
                .andExpect(content().string(""));

        verify(documentService).upload(eq("scooby"), contentCaptor.capture());

        UploadContent captured = contentCaptor.getValue();

        Assertions.assertEquals(4, captured.size());
        Assertions.assertEquals("file.txt", captured.name());
    }

    @Test
    void listDocuments() throws Exception {
        OffsetDateTime now = OffsetDateTime.parse("2026-12-10T12:00:00Z");
        OffsetDateTime now2 = now.minusMinutes(1);

        List<DocumentListing> documentListings = List.of(
                new DocumentListing(
                        UUID.randomUUID(),
                        "file",
                        8L,
                        "text/plain",
                        now
                ),
                new DocumentListing(
                        UUID.randomUUID(),
                        "file2",
                        12L,
                        "application/pdf",
                        now2
                )
        );

        when(documentService.listDocuments("scooby"))
                .thenReturn(documentListings);

        mockMvc.perform(get("/documents")
                        .with(jwt().jwt(jwt -> jwt.subject("scooby")))
                )
                .andExpect(status().is(200))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].documentId").value(documentListings.get(0).documentId().toString()))
                .andExpect(jsonPath("$[0].fileName").value("file"))
                .andExpect(jsonPath("$[0].fileSizeBytes").value(8))
                .andExpect(jsonPath("$[0].contentType").value("text/plain"))
                .andExpect(jsonPath("$[0].uploadedAt").value("2026-12-10T12:00:00Z"))
                .andExpect(jsonPath("$[0].ownerSubject").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[1].documentId").value(documentListings.get(1).documentId().toString()))
                .andExpect(jsonPath("$[1].fileName").value("file2"))
                .andExpect(jsonPath("$[1].fileSizeBytes").value(12))
                .andExpect(jsonPath("$[1].contentType").value("application/pdf"))
                .andExpect(jsonPath("$[1].uploadedAt").value("2026-12-10T11:59:00Z"))
                .andExpect(jsonPath("$[1].ownerSubject").doesNotHaveJsonPath());

    }

    @Test
    void listDocumentsEmptyList() throws Exception {
        when(documentService.listDocuments("scooby"))
                .thenReturn(Collections.emptyList());

        mockMvc.perform(get("/documents")
                        .with(jwt().jwt(jwt -> jwt.subject("scooby")))
                )
                .andExpect(status().is(200))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void getDocumentMetadata() throws Exception {
        UUID documentId = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.parse("2026-12-15T12:00:00Z");

        DocumentMetadata documentMetadata = new DocumentMetadata(
                documentId,
                "file",
                8L,
                "text/plain",
                now
        );
        when(documentService.getDocument(documentId, "scooby"))
                .thenReturn(documentMetadata);

        mockMvc.perform(get("/documents/" + documentId)
                        .with(jwt().jwt(jwt -> jwt.subject("scooby")))
                )
                .andExpect(status().is(200))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.documentId").value(documentMetadata.documentId().toString()))
                .andExpect(jsonPath("$.fileName").value(documentMetadata.fileName()))
                .andExpect(jsonPath("$.fileSizeBytes").value(documentMetadata.fileSizeBytes()))
                .andExpect(jsonPath("$.contentType").value(documentMetadata.contentType()))
                .andExpect(jsonPath("$.uploadedAt").value("2026-12-15T12:00:00Z"))
                .andExpect(jsonPath("$.ownerSubject").doesNotHaveJsonPath());
    }

    @Test
    void getDocumentMetadataWithInvalidId() throws Exception {
        mockMvc.perform(get("/documents/not-a-uuid")
                        .with(jwt())
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void downloadDocumentContent() throws Exception {
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(get("/documents/" + documentId + "/content")
                        .with(jwt())
                )
                .andExpect(status().is(200));
    }

    @Test
    void downloadDocumentContentWithInvalidId() throws Exception {
        mockMvc.perform(get("/documents/not-a-uuid/content")
                        .with(jwt())
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteDocument() throws Exception {
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(delete("/documents/" + documentId)
                        .with(jwt())
                )
                .andExpect(status().is(204))
                .andExpect(content().string(""));
    }

    @Test
    void noAuthenticationUploadDocument() throws Exception {
        mockMvc.perform(post("/documents"))
                .andExpect(status().is(401));

        verifyNoInteractions(documentService);
    }

    @Test
    void noAuthenticationListDocuments() throws Exception {
        mockMvc.perform(get("/documents"))
                .andExpect(status().is(401));

        verifyNoInteractions(documentService);
    }

    @Test
    void noAuthenticationGetDocumentMetadata() throws Exception {
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(get("/documents/" + documentId))
                .andExpect(status().is(401));

        verifyNoInteractions(documentService);
    }

    @Test
    void noAuthenticationDownloadDocumentContent() throws Exception {
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(get("/documents/" + documentId + "/content"))
                .andExpect(status().is(401));

        verifyNoInteractions(documentService);
    }

    @Test
    void noAuthenticationDeleteDocument() throws Exception {
        UUID documentId = UUID.randomUUID();

        mockMvc.perform(delete("/documents/" + documentId))
                .andExpect(status().is(401));

        verifyNoInteractions(documentService);
    }
}