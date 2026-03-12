package com.example.dmmcp.service;

import com.example.dmmcp.config.DatabaseProperties;
import com.example.dmmcp.util.SqlGuard;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * 与数据库交互的核心服务。
 *
 * 设计原则：
 * 1. schema / table / column 结构查询尽量走 JDBC 元数据，减少数据库方言耦合。
 * 2. 真正的 SQL 执行统一走 JdbcTemplate，降低样板代码。
 * 3. 返回值尽量序列化友好，方便直接塞给 MCP ToolResult。
 */
@Service
public class DatabaseExplorerService {

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    private final DatabaseProperties properties;

    public DatabaseExplorerService(DataSource dataSource, JdbcTemplate jdbcTemplate, DatabaseProperties properties) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
    }

    public Map<String, Object> ping() {
        String currentSchema;
        try (Connection connection = dataSource.getConnection()) {
            currentSchema = connection.getSchema();
        } catch (SQLException e) {
            throw new IllegalStateException("读取当前 schema 失败: " + e.getMessage(), e);
        }
        if (currentSchema == null || currentSchema.isBlank()) {
            currentSchema = properties.getSchema();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", "ok");
        result.put("schema", currentSchema);
        result.put("maxRows", properties.getMaxRows());
        return result;
    }

    public List<String> listSchemas() {
        Set<String> schemas = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            try (ResultSet rs = metaData.getSchemas()) {
                while (rs.next()) {
                    String schema = rs.getString("TABLE_SCHEM");
                    if (schema != null && isSchemaAllowed(schema)) {
                        schemas.add(schema);
                    }
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("读取 schema 失败: " + e.getMessage(), e);
        }
        return new ArrayList<>(schemas);
    }

    public List<Map<String, Object>> listTables(String schema) {
        String targetSchema = normalizeSchema(schema);
        List<Map<String, Object>> tables = new ArrayList<>();
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            try (ResultSet rs = metaData.getTables(connection.getCatalog(), targetSchema, "%", new String[]{"TABLE", "VIEW"})) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("schema", rs.getString("TABLE_SCHEM"));
                    row.put("tableName", rs.getString("TABLE_NAME"));
                    row.put("tableType", rs.getString("TABLE_TYPE"));
                    row.put("remarks", rs.getString("REMARKS"));
                    tables.add(row);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("读取表清单失败: " + e.getMessage(), e);
        }
        tables.sort(Comparator.comparing(item -> Objects.toString(item.get("tableName"), ""), String.CASE_INSENSITIVE_ORDER));
        return tables;
    }

    public Map<String, Object> describeTable(String schema, String tableName) {
        String targetSchema = normalizeSchema(schema);
        assertTableInput(tableName);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schema", targetSchema);
        result.put("tableName", tableName);

        List<Map<String, Object>> columns = new ArrayList<>();
        List<Map<String, Object>> primaryKeys = new ArrayList<>();

        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();

            try (ResultSet rs = metaData.getColumns(connection.getCatalog(), targetSchema, tableName, "%")) {
                while (rs.next()) {
                    Map<String, Object> column = new LinkedHashMap<>();
                    column.put("name", rs.getString("COLUMN_NAME"));
                    column.put("jdbcType", rs.getInt("DATA_TYPE"));
                    column.put("typeName", rs.getString("TYPE_NAME"));
                    column.put("columnSize", rs.getInt("COLUMN_SIZE"));
                    column.put("decimalDigits", rs.getInt("DECIMAL_DIGITS"));
                    column.put("nullable", rs.getInt("NULLABLE") == DatabaseMetaData.columnNullable);
                    column.put("defaultValue", rs.getString("COLUMN_DEF"));
                    column.put("remarks", rs.getString("REMARKS"));
                    column.put("ordinalPosition", rs.getInt("ORDINAL_POSITION"));
                    columns.add(column);
                }
            }

            try (ResultSet rs = metaData.getPrimaryKeys(connection.getCatalog(), targetSchema, tableName)) {
                while (rs.next()) {
                    Map<String, Object> pk = new LinkedHashMap<>();
                    pk.put("columnName", rs.getString("COLUMN_NAME"));
                    pk.put("keySeq", rs.getShort("KEY_SEQ"));
                    pk.put("pkName", rs.getString("PK_NAME"));
                    primaryKeys.add(pk);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("表结构读取失败: " + e.getMessage(), e);
        }

        result.put("columns", columns);
        result.put("primaryKeys", primaryKeys);
        result.put("columnCount", columns.size());
        return result;
    }

    public Map<String, Object> executeReadonlyQuery(String sql) {
        SqlGuard.assertReadonlyQuery(sql);

        List<Map<String, Object>> rows = jdbcTemplate.query(sql, rs -> {
            List<Map<String, Object>> data = new ArrayList<>();
            ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= columnCount; i++) {
                    String label = metaData.getColumnLabel(i);
                    row.put(label != null && !label.isBlank() ? label : metaData.getColumnName(i), rs.getObject(i));
                }
                data.add(row);
            }
            return data;
        });

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rowCount", rows.size());
        result.put("maxRows", properties.getMaxRows());
        result.put("rows", rows);
        return result;
    }

    private String normalizeSchema(String schema) {
        String target = schema;
        if (target == null || target.isBlank()) {
            target = properties.getSchema();
        }
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("必须提供 schema，或在配置中指定 app.database.schema");
        }
        if (!isSchemaAllowed(target)) {
            throw new IllegalArgumentException("schema 不在允许范围内: " + target);
        }
        return target.toUpperCase(Locale.ROOT);
    }

    private boolean isSchemaAllowed(String schema) {
        List<String> allowedSchemas = properties.getAllowedSchemas();
        if (allowedSchemas == null || allowedSchemas.isEmpty()) {
            return true;
        }
        return allowedSchemas.stream().anyMatch(item -> item.equalsIgnoreCase(schema));
    }

    private void assertTableInput(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("tableName 不能为空");
        }
        if (!tableName.matches("[A-Za-z0-9_\\$#]+")) {
            throw new IllegalArgumentException("tableName 包含非法字符");
        }
    }
}
