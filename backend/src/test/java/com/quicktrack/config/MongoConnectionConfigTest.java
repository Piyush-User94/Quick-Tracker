package com.quicktrack.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mongodb.ConnectionString;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.mongo.MongoConnectionDetails;
import org.springframework.boot.autoconfigure.mongo.MongoProperties;

class MongoConnectionConfigTest {
    @Test
    void appendsDefaultDatabaseWhenAtlasUriOmitsPath() {
        String resolved = MongoConnectionConfig.ensureDatabaseName(
                "mongodb+srv://user:pass@cluster0.example.mongodb.net",
                "quicktrack_db");

        assertEquals("mongodb+srv://user:pass@cluster0.example.mongodb.net/quicktrack_db", resolved);
        assertEquals("quicktrack_db", new ConnectionString(resolved).getDatabase());
    }

    @Test
    void appendsDefaultDatabaseWhenAtlasUriHasTrailingSlashAndQueryParams() {
        String resolved = MongoConnectionConfig.ensureDatabaseName(
                "  mongodb+srv://user:pass@cluster0.example.mongodb.net/?retryWrites=true&w=majority  ",
                "/quicktrack_db");

        assertEquals(
                "mongodb+srv://user:pass@cluster0.example.mongodb.net/quicktrack_db?retryWrites=true&w=majority",
                resolved);
        assertEquals("quicktrack_db", new ConnectionString(resolved).getDatabase());
    }

    @Test
    void appendsDefaultDatabaseWhenAtlasUriHasQueryParamsWithoutSlash() {
        String resolved = MongoConnectionConfig.ensureDatabaseName(
                "mongodb+srv://user:pass@cluster0.example.mongodb.net?retryWrites=true&w=majority",
                "quicktrack_db");

        assertEquals(
                "mongodb+srv://user:pass@cluster0.example.mongodb.net/quicktrack_db?retryWrites=true&w=majority",
                resolved);
        assertEquals("quicktrack_db", new ConnectionString(resolved).getDatabase());
    }

    @Test
    void preservesExplicitDatabaseInUri() {
        String uri = "mongodb+srv://user:pass@cluster0.example.mongodb.net/quicktrack_test?retryWrites=true&w=majority";
        assertEquals(uri, MongoConnectionConfig.ensureDatabaseName(uri, "quicktrack_db"));
    }

    @Test
    void rejectsBlankUri() {
        assertThrows(IllegalArgumentException.class,
                () -> MongoConnectionConfig.ensureDatabaseName("   ", "quicktrack_db"));
    }

    @Test
    void connectionDetailsBeanProvidesDefaultDatabaseWhenUriOmitsIt() {
        MongoProperties properties = new MongoProperties();
        properties.setUri("mongodb+srv://user:pass@cluster0.example.mongodb.net");

        MongoConnectionConfig config = new MongoConnectionConfig();
        MongoConnectionDetails details = config.mongoConnectionDetails(properties, "quicktrack_db");

        assertEquals("quicktrack_db", details.getConnectionString().getDatabase());
    }
}
