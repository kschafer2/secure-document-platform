package io.github.kschafer2.securedocumentplatform.application;

import io.github.kschafer2.securedocumentplatform.application.list.DocumentListing;
import io.github.kschafer2.securedocumentplatform.application.metadata.DocumentMetadata;
import io.github.kschafer2.securedocumentplatform.application.upload.UploadContent;

import java.util.List;
import java.util.UUID;

public interface DocumentService {

    UUID upload(String ownerSubject, UploadContent uploadContent);

    List<DocumentListing> listDocuments(String ownerSubject);

    DocumentMetadata getDocument(UUID documentId, String ownerSubject);
}