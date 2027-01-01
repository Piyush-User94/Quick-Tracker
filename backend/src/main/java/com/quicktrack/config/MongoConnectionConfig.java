package com.quicktrack.config;

import com.mongodb.ConnectionString;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.mongo.MongoConnectionDetails;
import org.springframework.boot.autoconfigure.mongo.MongoProperties;
import org.springframework.boot.autoconfigure.mongo.PropertiesMongoConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MongoConnectionConfig {
    static final String DEFAULT_DATABASE = "quicktrack_db";

    @Bean
    MongoConnectionDetails mongoConnectionDetails(
            MongoProperties properties,
            @Value("${app.mongodb.default-database:" + DEFAULT_DATABASE + "}") String defaultDatabase) {
        PropertiesMongoConnectionDetails delegate = new PropertiesMongoConnectionDetails(properties);
        String rawUri = properties.getUri();
        if (rawUri == null) {
            return delegate;
        }
        String effectiveDatabase = (properties.getDatabase() != null && !properties.getDatabase().isBlank())
                ? properties.getDatabase()
                : defaultDatabase;
        ConnectionString connectionString = new ConnectionString(ensureDatabaseName(rawUri, effectiveDatabase));
        return new MongoConnectionDetails() {
            @Override
            public ConnectionString getConnectionString() {
                return connectionString;
            }

            @Override
            public GridFs getGridFs() {
                return delegate.getGridFs();
            }
        };
    }

    public static String ensureDatabaseName(String uri, String defaultDatabase) {
        String trimmed = uri.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("MONGODB_URI must not be blank.");
        }
        ConnectionString parsed = new ConnectionString(trimmed);
        if (parsed.getDatabase() != null && !parsed.getDatabase().isBlank()) {
            return trimmed;
        }
        String db = normalizeDatabaseName(defaultDatabase);
        int schemeEnd = trimmed.indexOf("://");
        int searchFrom = schemeEnd >= 0 ? schemeEnd + 3 : 0;
        int queryStart = trimmed.indexOf('?', searchFrom);
        String withoutQuery = queryStart >= 0 ? trimmed.substring(0, queryStart) : trimmed;
        String query = queryStart >= 0 ? trimmed.substring(queryStart) : "";
        int pathStart = withoutQuery.indexOf('/', searchFrom);
        if (pathStart < 0) {
            return withoutQuery + "/" + db + query;
        }
        return withoutQuery.substring(0, pathStart + 1) + db + query;
    }

    private static String normalizeDatabaseName(String defaultDatabase) {
        if (defaultDatabase == null) {
            return DEFAULT_DATABASE;
        }
        String db = defaultDatabase.trim();
        while (db.startsWith("/")) {
            db = db.substring(1);
        }
        return db.isEmpty() ? DEFAULT_DATABASE : db;
    }
}
