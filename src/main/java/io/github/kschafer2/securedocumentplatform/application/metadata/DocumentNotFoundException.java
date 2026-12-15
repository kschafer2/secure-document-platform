package io.github.kschafer2.securedocumentplatform.application.metadata;

import java.util.UUID;

public class DocumentNotFoundException extends RuntimeException {
    public DocumentNotFoundException(UUID documentId, String ownerSubject, Throwable cause) {
        super(
                "Could not find document for document ID: " + documentId +
                        " and owner subject: " + ownerSubject,
                cause
        );
    }
}
