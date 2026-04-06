package com.example.testdata.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

import com.example.testdata.db.ConnectionManager;

/**
 * alert_counts_per_minute テーブルへの挿入を行うリポジトリ。
 *
 * このテーブルは一定間隔（本実装では 1 分単位）のアラート発生数を保持する。
 */
public class AlertCountsPerMinuteRepository {

    private static final String SQL =
            "INSERT INTO alert_counts_per_minute ("
                    + " unit_no"
                    + ", system_no"
                    + ", bucket_start"
                    + ", alerts_count"
                    + ") VALUES (?,?,?,?)";

    private final ConnectionManager connectionManager;

    public AlertCountsPerMinuteRepository(ConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    /**
     * 指定した分（bucket_start）におけるアラート数を挿入する。
     *
     * @param unitNo unit_no
     * @param systemNo system_no
     * @param bucketStart バケットの開始時刻（秒/ナノ秒は切り捨てる想定）
     * @param alertsCount 当該分のアラート数
     * @throws SQLException DB 操作失敗時
     */
    public void insert(
            int unitNo,
            int systemNo,
            LocalDateTime bucketStart,
            int alertsCount) throws SQLException {

        try (Connection con = connectionManager.getConnection();
             PreparedStatement ps = con.prepareStatement(SQL)) {

            ps.setInt(1, unitNo);
            ps.setInt(2, systemNo);
            ps.setTimestamp(3, Timestamp.valueOf(bucketStart));
            ps.setInt(4, alertsCount);

            ps.executeUpdate();
        }
    }
}