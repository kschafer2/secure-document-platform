package io.github.kschafer2.securedocumentplatform.integration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class ObjectStorageTestConfig {

    @Bean
    GenericContainer<?> seaweedFsContainer(
            @Value("${test.docker.seaweedfs-image}") String seaweedFsImage,
            @Value("${storage.seaweedfs.access-key}") String accessKey,
            @Value("${storage.seaweedfs.secret-key}") String secretKey,
            @Value("${storage.seaweedfs.bucket}") String bucket) {

        return new GenericContainer<>(DockerImageName.parse(seaweedFsImage))
                .withExposedPorts(8333)
                .withEnv("AWS_ACCESS_KEY_ID", accessKey)
                .withEnv("AWS_SECRET_ACCESS_KEY", secretKey)
                .withEnv("S3_BUCKET", bucket);
    }

    @Bean
    DynamicPropertyRegistrar seaweedFsDynamicProperties(GenericContainer<?> seaweedFsContainer) {
        return registry -> registry.add(
                "storage.seaweedfs.endpoint",
                () -> "http://" + seaweedFsContainer.getHost() + ":" + seaweedFsContainer.getMappedPort(8333)
        );
    }
}
