package com.example.dmmcp.mcp;

import com.example.dmmcp.config.McpServerProperties;
import com.example.dmmcp.service.DatabaseExplorerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP Server 启动器。
 *
 * Spring Boot 启动后，这里注册 MCP tools，并绑定到 STDIO transport。
 *
 * 整个数据流：
 * Codex/Claude -> STDIN(JSON-RPC) -> MCP SDK -> Tool Handler -> JDBC -> DM8
 *                              <- STDOUT(JSON-RPC) <-            <-
 */
@Component
public class McpServerBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(McpServerBootstrap.class);

    private final DatabaseExplorerService databaseExplorerService;
    private final McpServerProperties properties;

    public McpServerBootstrap(DatabaseExplorerService databaseExplorerService,
                              McpServerProperties properties) {
        this.databaseExplorerService = databaseExplorerService;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        ObjectMapper objectMapper = new ObjectMapper();
        JacksonMcpJsonMapper jsonMapper = new JacksonMcpJsonMapper(objectMapper);
        StdioServerTransportProvider transportProvider = new StdioServerTransportProvider(jsonMapper);

        McpSchema.Tool pingTool = McpSchema.Tool.builder()
                .name("ping")
                .description("检查 MCP Server 到达梦数据库的连接状态")
                .inputSchema(jsonMapper, """
                        {
                          "type": "object",
                          "properties": {},
                          "additionalProperties": false
                        }
                        """)
                .build();

        McpSchema.Tool listSchemasTool = McpSchema.Tool.builder()
                .name("list_schemas")
                .description("列出当前 MCP Server 允许访问的 schema 列表")
                .inputSchema(jsonMapper, """
                        {
                          "type": "object",
                          "properties": {},
                          "additionalProperties": false
                        }
                        """)
                .build();

        McpSchema.Tool listTablesTool = McpSchema.Tool.builder()
                .name("list_tables")
                .description("列出指定 schema 下的表和视图")
                .inputSchema(jsonMapper, """
                        {
                          "type": "object",
                          "properties": {
                            "schema": {
                              "type": "string",
                              "description": "schema 名称，为空时使用配置中的默认 schema"
                            }
                          },
                          "additionalProperties": false
                        }
                        """)
                .build();

        McpSchema.Tool describeTableTool = McpSchema.Tool.builder()
                .name("describe_table")
                .description("查看某张表的字段、主键等结构信息")
                .inputSchema(jsonMapper, """
                        {
                          "type": "object",
                          "required": ["tableName"],
                          "properties": {
                            "schema": {
                              "type": "string",
                              "description": "schema 名称，为空时使用配置中的默认 schema"
                            },
                            "tableName": {
                              "type": "string",
                              "description": "表名"
                            }
                          },
                          "additionalProperties": false
                        }
                        """)
                .build();

        McpSchema.Tool executeQueryTool = McpSchema.Tool.builder()
                .name("execute_query")
                .description("执行只读 SQL 查询，仅允许 SELECT / WITH")
                .inputSchema(jsonMapper, """
                        {
                          "type": "object",
                          "required": ["sql"],
                          "properties": {
                            "sql": {
                              "type": "string",
                              "description": "只读 SQL 查询语句"
                            }
                          },
                          "additionalProperties": false
                        }
                        """)
                .build();

        McpServerFeatures.SyncToolSpecification pingSpec = McpServerFeatures.SyncToolSpecification.builder()
                .tool(pingTool)
                .callHandler((exchange, request) -> success(databaseExplorerService.ping()))
                .build();

        McpServerFeatures.SyncToolSpecification listSchemasSpec = McpServerFeatures.SyncToolSpecification.builder()
                .tool(listSchemasTool)
                .callHandler((exchange, request) -> success(Map.of("schemas", databaseExplorerService.listSchemas())))
                .build();

        McpServerFeatures.SyncToolSpecification listTablesSpec = McpServerFeatures.SyncToolSpecification.builder()
                .tool(listTablesTool)
                .callHandler((exchange, request) -> {
                    String schema = stringArg(request.arguments(), "schema");
                    return success(Map.of("tables", databaseExplorerService.listTables(schema)));
                })
                .build();

        McpServerFeatures.SyncToolSpecification describeTableSpec = McpServerFeatures.SyncToolSpecification.builder()
                .tool(describeTableTool)
                .callHandler((exchange, request) -> {
                    String schema = stringArg(request.arguments(), "schema");
                    String tableName = requiredStringArg(request.arguments(), "tableName");
                    return success(databaseExplorerService.describeTable(schema, tableName));
                })
                .build();

        McpServerFeatures.SyncToolSpecification executeQuerySpec = McpServerFeatures.SyncToolSpecification.builder()
                .tool(executeQueryTool)
                .callHandler((exchange, request) -> {
                    String sql = requiredStringArg(request.arguments(), "sql");
                    return success(databaseExplorerService.executeReadonlyQuery(sql));
                })
                .build();

        McpServer.sync(transportProvider)
                .jsonMapper(jsonMapper)
                .serverInfo(properties.getServerName(), properties.getVersion())
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).build())
                .tools(List.of(pingSpec, listSchemasSpec, listTablesSpec, describeTableSpec, executeQuerySpec))
                .build();

        log.info("MCP server started. name={}, version={}, database={}",
                properties.getServerName(), properties.getVersion(), properties.getLogicalDatabaseName());
    }

    private McpSchema.CallToolResult success(Object payload) {
        try {
            String text = new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(payload);
            return McpSchema.CallToolResult.builder()
                    .addTextContent(text)
                    .structuredContent(payload)
                    .isError(false)
                    .build();
        } catch (Exception e) {
            return McpSchema.CallToolResult.builder()
                    .addTextContent("序列化结果失败: " + e.getMessage())
                    .isError(true)
                    .build();
        }
    }

    private String stringArg(Map<String, Object> arguments, String name) {
        if (arguments == null) {
            return null;
        }
        Object value = arguments.get(name);
        return value == null ? null : String.valueOf(value);
    }

    private String requiredStringArg(Map<String, Object> arguments, String name) {
        String value = stringArg(arguments, name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("缺少参数: " + name);
        }
        return value;
    }
}
