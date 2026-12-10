package io.github.kschafer2.securedocumentplatform.application.upload;

import io.github.kschafer2.securedocumentplatform.application.upload.exception.ContentTypeDetectionException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

class ContentTypeDetectorTest {

    ContentTypeDetector contentTypeDetector = new ContentTypeDetector();

    @Test
    @DisplayName("Detect succ")
    void detectSuccess() {
        ByteArrayInputStream inputStream = new ByteArrayInputStream("file".getBytes());

        String detectedContentType = contentTypeDetector.detect(inputStream);

        Assertions.assertEquals("text/plain", detectedContentType);
    }

    @Test
    void detectFailure() throws IOException {
        try (InputStream inputStream = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException();
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                throw new IOException();
            }
        }) {
            Assertions.assertThrows(
                    ContentTypeDetectionException.class,
                    () -> contentTypeDetector.detect(inputStream)
            );
        }
    }
}