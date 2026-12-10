package io.github.kschafer2.securedocumentplatform.application.upload;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.UUID;

class UuidV7GeneratorTest {

    UuidV7Generator uuidV7Generator = new UuidV7Generator();

    @Test
    void generate() {
        UUID id = uuidV7Generator.generate();
        Assertions.assertEquals(UUID.class, id.getClass());
        Assertions.assertEquals(7, id.version());
    }
}