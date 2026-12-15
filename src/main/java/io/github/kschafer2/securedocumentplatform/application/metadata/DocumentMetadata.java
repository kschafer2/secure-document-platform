package io.github.kschafer2.securedocumentplatform.application.metadata;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DocumentMetadata(
        UUID documentId,
        String fileName,
        long fileSizeBytes,
        String contentType,
        OffsetDateTime uploadedAt
) {}
