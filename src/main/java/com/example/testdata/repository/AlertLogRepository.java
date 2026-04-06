package com.example.testdata.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

import com.example.testdata.db.ConnectionManager;

/**
 * alert_log テーブルへの挿入を行うリポジトリ。
 *
 * insert メソッドは警報発生を表すレコードを追加する。
 */
public class AlertLogRepository {

    private static final String SQL =
            "INSERT INTO alert_log ("
                    + " unit_no"
                    + ", occurred_at"
                    + ", action_type"
                    + ", alert_tag"
                    + ", alert_name_1"
                    + ", alert_name_2"
                    + ", alert_severity"
                    + ", column_no"
                    + ", firsthit"
                    + ", flick"
                    + ", yokoku_color"
                    + ") VALUES (?,?,?,?,?,?,?,?,?,?,?)";

    private final ConnectionManager connectionManager;

    public AlertLogRepository(ConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    /**
     * alert_log テーブルに 1 レコード挿入する。
     *
     * @param unitNo unit_no
     * @param occurredAt 発生日時
     * @param actionType アクション種別（例: "OCCUR"）
     * @param alertTag 警報タグ
     * @param alertName1 表示名1
     * @param alertName2 表示名2
     * @param alertSeverity 警報の厳密度（例: warn/alert）
     * @param columnNo カラム番号（nullable）
     * @param firsthit 初回検知フラグ
     * @param flick フリック表示の有無
     * @param yokokuColor 表示色
     * @throws SQLException DB 操作失敗時
     */
    public void insert(
            int unitNo,
            LocalDateTime occurredAt,
            String actionType,
            String alertTag,
            String alertName1,
            String alertName2,
            String alertSeverity,
            Integer columnNo,
            boolean firsthit,
            boolean flick,
            String yokokuColor) throws SQLException {

        try (Connection con = connectionManager.getConnection();
             PreparedStatement ps = con.prepareStatement(SQL)) {

            ps.setInt(1, unitNo);
            ps.setTimestamp(2, Timestamp.valueOf(occurredAt));
            ps.setString(3, actionType);
            ps.setString(4, alertTag);
            ps.setString(5, alertName1);
            ps.setString(6, alertName2);
            ps.setString(7, alertSeverity);

            if (columnNo != null) {
                ps.setInt(8, columnNo.intValue());
            } else {
                ps.setNull(8, java.sql.Types.INTEGER);
            }

            ps.setBoolean(9, firsthit);
            ps.setBoolean(10, flick);
            ps.setString(11, yokokuColor);

            ps.executeUpdate();
        }
    }
}