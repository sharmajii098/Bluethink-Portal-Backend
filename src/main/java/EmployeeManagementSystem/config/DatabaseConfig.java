
package EmployeeManagementSystem.config;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class DatabaseConfig {

    @Bean
    @Primary
    @ConfigurationProperties(prefix = "spring.datasource")
    public DataSourceProperties primaryDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(name = "dataSource")
    @Primary
    public DataSource primaryDataSource(
            @Qualifier("primaryDataSourceProperties") DataSourceProperties properties,
            Environment environment) {
        DataSource dataSource = properties.initializeDataSourceBuilder().build();
        if (environment.acceptsProfiles(Profiles.of("oracle"))) {
            if (!(dataSource instanceof HikariDataSource hikariDataSource)) {
                throw new IllegalStateException("Oracle profile requires a Hikari connection pool.");
            }
            hikariDataSource.setConnectionInitSql("ALTER SESSION DISABLE PARALLEL DML");
        }
        return dataSource;
    }

    @Bean
    @Profile("!oracle")
    @ConfigurationProperties(prefix = "app.vector.datasource")
    public DataSourceProperties vectorDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(name = "vectorDataSource")
    @Profile("!oracle")
    public DataSource vectorDataSource(
            @Qualifier("vectorDataSourceProperties")
            DataSourceProperties properties) {

        return properties.initializeDataSourceBuilder().build();
    }

    @Bean(name = "vectorDataSource")
    @Profile("oracle")
    public DataSource oracleVectorDataSource(
            @Qualifier("dataSource") DataSource dataSource) {

        return dataSource;
    }

    @Bean(name = "vectorJdbcTemplate")
    public JdbcTemplate vectorJdbcTemplate(
            @Qualifier("vectorDataSource") DataSource dataSource) {

        return new JdbcTemplate(dataSource);
    }
}
