package com.example.dmmcp.util;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * SQL 安全防线。
 *
 * 这里不是要做“完美 SQL 解析器”，而是做第一道低成本拦截：
 * 1. 仅允许 SELECT / WITH 查询。
 * 2. 禁止多语句。
 * 3. 禁止常见 DDL / DML / 管理语句。
 *
 * 为什么这样设计：
 * - MCP 由 LLM 驱动，天然存在“误生成 SQL”的风险。
 * - 对数据库类工具，第一优先级不是功能多，而是“不能误写库”。
 */
public final class SqlGuard {

    private static final Pattern FORBIDDEN = Pattern.compile(
            "\\b(insert|update|delete|merge|drop|alter|truncate|create|grant|revoke|comment|call|execute|exec|begin|declare|commit|rollback)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern LINE_COMMENT = Pattern.compile("--[^\\r\\n]*");
    private static final Pattern STRING_LITERAL = Pattern.compile("'(?:''|[^'])*'");

    private SqlGuard() {
    }

    public static void assertReadonlyQuery(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new IllegalArgumentException("SQL 不能为空");
        }

        String normalized = sql.trim().toLowerCase(Locale.ROOT);
        String inspected = sanitizeForInspection(normalized).trim();

        if (!(inspected.startsWith("select") || inspected.startsWith("with"))) {
            throw new IllegalArgumentException("仅允许 SELECT / WITH 查询");
        }

        // 粗粒度禁用多语句；对 AI 场景足够实用。
        String withoutTrailingSemicolon = inspected.endsWith(";")
                ? inspected.substring(0, inspected.length() - 1)
                : inspected;
        if (withoutTrailingSemicolon.contains(";")) {
            throw new IllegalArgumentException("不允许执行多语句 SQL");
        }

        if (FORBIDDEN.matcher(inspected).find()) {
            throw new IllegalArgumentException("检测到危险关键字，仅允许只读查询");
        }
    }

    private static String sanitizeForInspection(String sql) {
        String withoutBlockComments = BLOCK_COMMENT.matcher(sql).replaceAll(" ");
        String withoutLineComments = LINE_COMMENT.matcher(withoutBlockComments).replaceAll(" ");
        return STRING_LITERAL.matcher(withoutLineComments).replaceAll("''");
    }
}
