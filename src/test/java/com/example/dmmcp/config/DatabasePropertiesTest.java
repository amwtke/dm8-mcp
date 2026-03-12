package com.example.dmmcp.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabasePropertiesTest {

    @Test
    void acceptsValidConfiguration() {
        DatabaseProperties properties = new DatabaseProperties();
        properties.setUrl("jdbc:dm://127.0.0.1:5236");
        properties.setUsername("dm_readonly");
        properties.setPassword("secret");
        properties.setSchema("APP_SCHEMA");
        properties.setAllowedSchemas(List.of("APP_SCHEMA"));
        properties.setMaxRows(200);
        properties.setQueryTimeoutSeconds(15);

        assertDoesNotThrow(properties::validate);
    }

    @Test
    void rejectsEmptyAllowedSchemas() {
        DatabaseProperties properties = baseProperties();
        properties.setAllowedSchemas(List.of());

        assertThrows(IllegalStateException.class, properties::validate);
    }

    @Test
    void rejectsSchemaOutsideAllowlist() {
        DatabaseProperties properties = baseProperties();
        properties.setSchema("OTHER_SCHEMA");

        assertThrows(IllegalStateException.class, properties::validate);
    }

    @Test
    void rejectsBlankCredentials() {
        DatabaseProperties properties = baseProperties();
        properties.setPassword(" ");

        assertThrows(IllegalStateException.class, properties::validate);
    }

    private DatabaseProperties baseProperties() {
        DatabaseProperties properties = new DatabaseProperties();
        properties.setUrl("jdbc:dm://127.0.0.1:5236");
        properties.setUsername("dm_readonly");
        properties.setPassword("secret");
        properties.setSchema("APP_SCHEMA");
        properties.setAllowedSchemas(List.of("APP_SCHEMA"));
        properties.setMaxRows(200);
        properties.setQueryTimeoutSeconds(15);
        return properties;
    }
}
