package com.example.dmmcp.config;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 数据库访问相关配置。
 */
@ConfigurationProperties(prefix = "app.database")
public class DatabaseProperties {

    /** JDBC URL，例如 jdbc:dm://127.0.0.1:5236 */
    private String url;

    /** 用户名 */
    private String username;

    /** 密码 */
    private String password;

    /** 驱动类名。达梦常见为 dm.jdbc.driver.DmDriver */
    private String driverClassName = "dm.jdbc.driver.DmDriver";

    /** 默认 schema，可选 */
    private String schema;

    /** 允许 AI 访问的 schema 白名单 */
    private List<String> allowedSchemas = new ArrayList<>();

    /** 每次 execute_query 最多返回多少行 */
    private int maxRows = 200;

    /** 查询超时时间（秒） */
    private int queryTimeoutSeconds = 15;

    @PostConstruct
    void validate() {
        requireText(url, "app.database.url 不能为空");
        requireText(username, "app.database.username 不能为空");
        requireText(password, "app.database.password 不能为空");

        if (allowedSchemas == null || allowedSchemas.isEmpty()) {
            throw new IllegalStateException("app.database.allowed-schemas 至少需要配置一个 schema");
        }

        boolean hasBlankSchema = allowedSchemas.stream().anyMatch(item -> item == null || item.isBlank());
        if (hasBlankSchema) {
            throw new IllegalStateException("app.database.allowed-schemas 不能包含空白值");
        }

        if (maxRows <= 0) {
            throw new IllegalStateException("app.database.max-rows 必须大于 0");
        }

        if (queryTimeoutSeconds <= 0) {
            throw new IllegalStateException("app.database.query-timeout-seconds 必须大于 0");
        }

        if (schema != null && !schema.isBlank()) {
            boolean schemaAllowed = allowedSchemas.stream().anyMatch(item -> item.equalsIgnoreCase(schema));
            if (!schemaAllowed) {
                throw new IllegalStateException("app.database.schema 必须包含在 app.database.allowed-schemas 中");
            }
        }
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getDriverClassName() {
        return driverClassName;
    }

    public void setDriverClassName(String driverClassName) {
        this.driverClassName = driverClassName;
    }

    public String getSchema() {
        return schema;
    }

    public void setSchema(String schema) {
        this.schema = schema;
    }

    public List<String> getAllowedSchemas() {
        return allowedSchemas;
    }

    public void setAllowedSchemas(List<String> allowedSchemas) {
        this.allowedSchemas = allowedSchemas;
    }

    public int getMaxRows() {
        return maxRows;
    }

    public void setMaxRows(int maxRows) {
        this.maxRows = maxRows;
    }

    public int getQueryTimeoutSeconds() {
        return queryTimeoutSeconds;
    }

    public void setQueryTimeoutSeconds(int queryTimeoutSeconds) {
        this.queryTimeoutSeconds = queryTimeoutSeconds;
    }

    private void requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(message);
        }
    }
}
