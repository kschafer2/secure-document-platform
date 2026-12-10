package io.github.kschafer2.securedocumentplatform.integration.test;

import io.github.kschafer2.securedocumentplatform.application.DocumentService;
import io.github.kschafer2.securedocumentplatform.security.SecurityConfig;
import io.github.kschafer2.securedocumentplatform.web.controller.DocumentController;
import io.github.kschafer2.securedocumentplatform.web.error.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = {
                MultipartLimitIntegrationTests.Config.class,
                DocumentController.class,
                ApiExceptionHandler.class,
                SecurityConfig.class
        },
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles("test")
class MultipartLimitIntegrationTests {

    private static final String TOKEN = "test-token";

    @LocalServerPort
    int port;

    @MockitoBean
    DocumentService documentService;

    @MockitoBean
    JwtDecoder jwtDecoder;

    private RestTestClient client;

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration(exclude = {
            DataSourceAutoConfiguration.class,
            FlywayAutoConfiguration.class
    })
    static class Config {
    }

    @BeforeEach
    void init() {
        client = RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();

        Jwt jwt = Jwt.withTokenValue(TOKEN)
                .header("alg", "RS256")
                .subject("test-user")
                .build();

        when(jwtDecoder.decode(TOKEN)).thenReturn(jwt);
    }

    @Test
    @DisplayName("Returns 413 FILE_TOO_LARGE when the multipart file-size limit is exceeded")
    void exceedsMultipartFileSizeLimit() {
        MultiValueMap<String, Object> parts =
                new LinkedMultiValueMap<>();

        parts.add("file", createFile("file.txt", 1500));

        assertMultipartRejected(parts);
    }

    @Test
    @DisplayName("Returns 413 FILE_TOO_LARGE when the multipart request-size limit is exceeded")
    void exceedsMultipartRequestSizeLimit() {
        MultiValueMap<String, Object> parts =
                new LinkedMultiValueMap<>();

        parts.add("file", createFile("file.txt", 800));
        parts.add("extra1", createFile("extra1.txt", 800));
        parts.add("extra2", createFile("extra2.txt", 800));

        assertMultipartRejected(parts);
    }

    private void assertMultipartRejected(
            MultiValueMap<String, Object> parts
    ) {
        client.post()
                .uri("/documents")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts)
                .exchange()
                .expectStatus().isEqualTo(413)
                .expectBody()
                .jsonPath("$.status").isEqualTo(413)
                .jsonPath("$.code").isEqualTo("FILE_TOO_LARGE")
                .jsonPath("$.detail").isEqualTo("The document file is too large.");

        verifyNoInteractions(documentService);
    }

    private ByteArrayResource createFile(String filename, int size) {
        return new ByteArrayResource(new byte[size]) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
    }
}