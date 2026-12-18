package com.inspirecamp7.techblog.global.config;

import javax.sql.DataSource;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration(proxyBeanMethods = false)
public class DataSourceConfig {

    // MariaDB Properties
    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties appDataSourceProperties() {
        return new DataSourceProperties();
    }

    // MariaDB DataSource
    @Bean
    @Primary
    public DataSource appDataSource(
            @Qualifier("appDataSourceProperties")
            DataSourceProperties properties
    ) {
        return properties.initializeDataSourceBuilder().build();
    }

    // PostgreSQL Properties
    @Bean
    @ConfigurationProperties("vector.datasource")
    public DataSourceProperties vectorDataSourceProperties() {
        return new DataSourceProperties();
    }

    // PostgreSQL DataSource
    @Bean
    public DataSource vectorDataSource(
            @Qualifier("vectorDataSourceProperties")
            DataSourceProperties properties
    ) {
        return properties.initializeDataSourceBuilder().build();
    }

    // PGVectorStore
    @Bean
    public PgVectorStore appVectorStore(
            @Qualifier("vectorDataSource") DataSource dataSource,
            EmbeddingModel embeddingModel
    ) {
        return PgVectorStore.builder(
                        new JdbcTemplate(dataSource),
                        embeddingModel
                )
                .dimensions(1536)
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .indexType(PgVectorStore.PgIndexType.HNSW)
                .initializeSchema(true)
                .build();
    }
}