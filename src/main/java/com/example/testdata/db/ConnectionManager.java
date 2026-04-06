package com.example.testdata.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * DB コネクションを提供する薄いラッパー。
 *
 * 注意点:
 * - 現在は単純に DriverManager.getConnection を呼んでいる。小規模ツール用途向け。
 * - 実運用では接続プール（HikariCP など）を利用することを推奨する。
 */
public class ConnectionManager {

    private final String url;
    private final String user;
    private final String password;

    public ConnectionManager(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * 新しい JDBC Connection を返す。
     * 呼び出し側は try-with-resources などで確実にクローズする必要がある。
     *
     * 例:
     * try (Connection con = connectionManager.getConnection()) {
     *     // DB 操作
     * }
     *
     * 例外:
     * - 接続失敗時は SQLException を投げる（認証失敗、ネットワーク、JDBC URL の誤りなど）
     *
     * @return 新しい Connection
     * @throws SQLException 接続に失敗した場合
     */
    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }
}