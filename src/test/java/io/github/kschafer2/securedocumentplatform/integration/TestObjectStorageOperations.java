package io.github.kschafer2.securedocumentplatform.integration;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;

import java.util.UUID;

public class TestObjectStorageOperations {

    private TestObjectStorageOperations() {
    }

    public static void cleanBucket(S3Client s3Client, String bucket) {
        while(true) {
            var contents = s3Client.listObjectsV2(
                    request -> request.bucket(bucket).build()
            ).contents();

            if (contents.isEmpty()) {
                return;
            }
            var keys = contents.stream().map(object ->
                    ObjectIdentifier.builder().key(object.key()).build()
            ).toList();

            var response = s3Client.deleteObjects(request ->
                    request.bucket(bucket).delete(delete -> delete.objects(keys))
            );

            if(!response.errors().isEmpty()) {
                throw new IllegalStateException("failed to delete objects: " + response.errors());
            }
        }
    }

    public static byte[] getObjectBytes(S3Client s3Client, String bucket, UUID key) {
        return s3Client.getObjectAsBytes(
                GetObjectRequest.builder().bucket(bucket).key(key.toString()).build()
        ).asByteArray();
    }
}
