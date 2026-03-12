package com.example.dmmcp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MCP Server 自身配置。
 */
@ConfigurationProperties(prefix = "app.mcp")
public class McpServerProperties {

    /** MCP server 名称，客户端里会看到 */
    private String serverName = "dm-mcp-server";

    /** 版本号 */
    private String version = "1.0.0";

    /** 工具描述里展示的逻辑系统名 */
    private String logicalDatabaseName = "Dameng-DM8";

    public String getServerName() {
        return serverName;
    }

    public void setServerName(String serverName) {
        this.serverName = serverName;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getLogicalDatabaseName() {
        return logicalDatabaseName;
    }

    public void setLogicalDatabaseName(String logicalDatabaseName) {
        this.logicalDatabaseName = logicalDatabaseName;
    }
}
