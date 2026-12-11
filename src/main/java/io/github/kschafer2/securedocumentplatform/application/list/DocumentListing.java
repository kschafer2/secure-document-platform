package io.github.kschafer2.securedocumentplatform.application.list;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DocumentListing(
        UUID documentId,
        String fileName,
        long fileSizeBytes,
        String contentType,
        OffsetDateTime uploadedAt
) {}
