package com.example.dmmcp.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

/**
 * 数据源配置。
 *
 * 为什么单独写：
 * - 便于显式控制只读、连接池大小、初始化 SQL。
 * - 避免把数据库连接细节散落在业务类中。
 */
@Configuration
public class DataSourceConfig {

    @Bean
    public DataSource dataSource(DatabaseProperties properties) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(properties.getUrl());
        config.setUsername(properties.getUsername());
        config.setPassword(properties.getPassword());
        config.setDriverClassName(properties.getDriverClassName());
        config.setMaximumPoolSize(4);
        config.setMinimumIdle(1);
        config.setAutoCommit(true);
        config.setReadOnly(true);
        config.setPoolName("dm-mcp-pool");

        if (properties.getSchema() != null && !properties.getSchema().isBlank()) {
            // 大部分 JDBC 驱动会在连接建立后尝试设置默认 schema。
            config.setSchema(properties.getSchema());
        }

        return new HikariDataSource(config);
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource, DatabaseProperties properties) {
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.setQueryTimeout(properties.getQueryTimeoutSeconds());
        jdbcTemplate.setMaxRows(properties.getMaxRows());
        return jdbcTemplate;
    }
}
