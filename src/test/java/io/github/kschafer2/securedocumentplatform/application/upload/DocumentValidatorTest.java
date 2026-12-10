package io.github.kschafer2.securedocumentplatform.application.upload;

import io.github.kschafer2.securedocumentplatform.application.upload.exception.EmptyFileException;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.InvalidDocumentFileNameException;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.TooLargeFileException;
import io.github.kschafer2.securedocumentplatform.application.upload.exception.UnsupportedFileContentTypeException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

class DocumentValidatorTest {

    DocumentValidator documentValidator = new DocumentValidator();

    @Test
    void validateFileSizeMin() {
        Assertions.assertDoesNotThrow(
                () -> documentValidator.validateFileSize(1L)
        );
    }

    @Test
    void validateFileSizeMax() {
        Assertions.assertDoesNotThrow(
                () -> documentValidator.validateFileSize(DocumentValidator.MAX_FILE_SIZE_BYTES)
        );
    }

    @Test
    void validateFileSizeEmptyFileException() {
        Assertions.assertThrows(
                EmptyFileException.class,
                () -> documentValidator.validateFileSize(0)
        );
    }

    @Test
    void validateFileSizeTooLargeFileException() {
        Assertions.assertThrows(
                TooLargeFileException.class,
                () -> documentValidator.validateFileSize(DocumentValidator.MAX_FILE_SIZE_BYTES + 1)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "valid",
            "valid.txt",
            "v_a lid.pdf"
    })
    void validateFileName(String fileName) {
        Assertions.assertDoesNotThrow(() -> documentValidator.validateFileName(fileName));
    }

    static Stream<String> invalidFileNames() {
        return Stream.of(
                "",
                " ",
                "   ",
                ".",
                "..",
                "bad/name",
                "bad\\name",
                "bad\tname",
                "a".repeat(256)
        );
    }

    @ParameterizedTest
    @MethodSource("invalidFileNames")
    void validateFileNameInvalidDocumentFileNameException(String fileName) {
        Assertions.assertThrows(
                InvalidDocumentFileNameException.class,
                () -> documentValidator.validateFileName(fileName)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "application/pdf",
            "text/plain",
            "image/jpeg",
            "image/png"
    })
    void validateContentType(String contentType) {
        Assertions.assertDoesNotThrow(
                () -> documentValidator.validateContentType(contentType)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "application/json",
            "application/xml",
            "text/javascript",
            "image/bmp"
    })
    void validateContentTypeUnsupportedFileContentTypeException(String contentType) {
        Assertions.assertThrows(
                UnsupportedFileContentTypeException.class,
                () -> documentValidator.validateContentType(contentType)
        );
    }
}