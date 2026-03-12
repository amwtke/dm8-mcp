package com.example.dmmcp;

import com.example.dmmcp.config.DatabaseProperties;
import com.example.dmmcp.config.McpServerProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 应用入口。
 *
 * 说明：
 * 1. 这是一个“本地进程式”的 MCP Server，默认走 STDIO。
 * 2. 非 Web 服务，不对外暴露 HTTP 端口，更适合给 Codex / Claude Desktop / Cursor 这种本地客户端接入。
 * 3. Spring Boot 主要承担配置管理、依赖注入、JDBC 连接池管理等职责。
 */
@SpringBootApplication
@EnableConfigurationProperties({DatabaseProperties.class, McpServerProperties.class})
public class DmMcpApplication {

    public static void main(String[] args) {
        SpringApplication.run(DmMcpApplication.class, args);
    }
}
