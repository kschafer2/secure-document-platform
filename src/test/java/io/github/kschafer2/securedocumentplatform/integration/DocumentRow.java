package io.github.kschafer2.securedocumentplatform.integration;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DocumentRow(
        UUID documentId,
        String ownerSubject,
        String fileName,
        Long fileSizeBytes,
        String contentType,
        OffsetDateTime uploadedAt
) {}
