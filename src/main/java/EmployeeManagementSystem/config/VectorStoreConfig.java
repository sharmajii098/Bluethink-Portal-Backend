package EmployeeManagementSystem.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.mariadb.MariaDBVectorStore;
import org.springframework.ai.vectorstore.oracle.OracleVectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class VectorStoreConfig {

    @Bean
    @Profile("!oracle")
    @ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
    public VectorStore employeeVectorStore(
            @Qualifier("vectorJdbcTemplate") JdbcTemplate jdbcTemplate,
            EmbeddingModel embeddingModel,
            @Value("${spring.ai.vectorstore.mariadb.table-name:vector_store}") String tableName) {

        return MariaDBVectorStore.builder(jdbcTemplate, embeddingModel)
                .vectorTableName(tableName)
                .dimensions(1024)
                .initializeSchema(true)
                .build();
    }

    @Bean
    @Profile("oracle")
    @ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
    public VectorStore employeeOracleVectorStore(
            @Qualifier("vectorJdbcTemplate") JdbcTemplate jdbcTemplate,
            EmbeddingModel embeddingModel,
            @Value("${spring.ai.vectorstore.oracle.initialize-schema:false}") boolean initializeSchema) {

        return OracleVectorStore.builder(jdbcTemplate, embeddingModel)
                .tableName("vector_store")
                .distanceType(OracleVectorStore.OracleVectorStoreDistanceType.COSINE)
                .indexType(OracleVectorStore.OracleVectorStoreIndexType.NONE)
                .dimensions(1024)
                .initializeSchema(initializeSchema)
                .build();
    }
}