package com.smartmeeting.dao;

import com.smartmeeting.config.AppConfig;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** 数据库工具类：连接管理与建库建表。 */
public final class DBUtil {

    private DBUtil() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(AppConfig.dbUrl(), AppConfig.dbUser(), AppConfig.dbPassword());
    }

    /** 读取 classpath:/db/schema.sql 并依次执行，确保数据库与表存在。 */
    public static void initSchema() {
        String sql;
        try (InputStream in = DBUtil.class.getResourceAsStream("/db/schema.sql")) {
            if (in == null) {
                throw new IllegalStateException("缺少 /db/schema.sql");
            }
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("读取数据库脚本失败", e);
        }
        String url = AppConfig.dbUrl();
        int q = url.indexOf('?');
        String query = q >= 0 ? url.substring(q) : "";
        String base = q >= 0 ? url.substring(0, q) : url;
        // 先连接到 MySQL 服务实例（不指定库），执行建库语句
        String serverUrl = base.substring(0, base.lastIndexOf('/') + 1) + query;
        try (Connection conn = DriverManager.getConnection(serverUrl, AppConfig.dbUser(), AppConfig.dbPassword());
             Statement st = conn.createStatement()) {
            StringBuilder sb = new StringBuilder();
            for (String line : sql.split("\\R")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("--")) {
                    continue;
                }
                sb.append(line).append('\n');
                if (t.endsWith(";")) {
                    String stmt = sb.toString().trim();
                    stmt = stmt.substring(0, stmt.length() - 1);
                    if (!stmt.isBlank()) {
                        st.execute(stmt);
                    }
                    sb.setLength(0);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("初始化数据库失败：" + e.getMessage(), e);
        }
    }
}