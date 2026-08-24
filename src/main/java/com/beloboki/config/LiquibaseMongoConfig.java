package com.beloboki.config;

import com.mongodb.client.MongoClient;
import jakarta.annotation.PostConstruct;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.ext.mongodb.database.MongoConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@ConditionalOnProperty(name = "spring.liquibase.enabled", havingValue = "true", matchIfMissing = true)
@Slf4j
public class LiquibaseMongoConfig {

    private final MongoClient mongoClient;

    @Value("${spring.data.mongodb.database:payment-db}")
    private String databaseName;

    @Value("${spring.liquibase.change-log:db/changelog/db.changelog-master.xml}")
    private String changeLog;

    public LiquibaseMongoConfig(MongoClient mongoClient) {
        this.mongoClient = mongoClient;
    }

    @PostConstruct
    public void runLiquibase() {
        try {
            log.info("Running Liquibase MongoDB migrations on database: {}", databaseName);
            MongoConnection connection = new MongoConnection() {
                @Override
                public void close() {
                }
            };
            connection.setMongoClient(mongoClient);
            connection.setMongoDatabase(mongoClient.getDatabase(databaseName));

            Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(connection);
            try (Liquibase liquibase = new Liquibase(changeLog, new ClassLoaderResourceAccessor(), database)) {
                liquibase.update(new Contexts(), new LabelExpression());
                log.info("Liquibase MongoDB migrations executed successfully.");
            }
        } catch (Exception e) {
            log.error("Liquibase MongoDB migration failed", e);
            throw new IllegalStateException("Failed to run Liquibase migrations for MongoDB", e);
        }
    }
}
