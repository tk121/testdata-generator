package com.example.testdata.repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

import com.example.testdata.db.ConnectionManager;

/**
 * operation_log テーブルへの挿入を行うリポジトリ。
 *
 * 各メソッドは DB への単純な INSERT を行う。トランザクション制御は呼び出し側で必要に応じて行う。
 */
public class OperationLogRepository {

    private static final String SQL =
            "INSERT INTO operation_log ("
                    + " unit_no"
                    + ", graphic_type"
                    + ", vdu_no"
                    + ", occurred_at"
                    + ", action_type"
                    + ", page_id"
                    + ", control_id"
                    + ", button_id"
                    + ", value"
                    + ") VALUES (?,?,?,?,?,?,?,?,?)";

    private final ConnectionManager connectionManager;

    public OperationLogRepository(ConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    /**
     * operation_log テーブルに 1 レコード挿入する。
     *
     * @param unitNo unit_no
     * @param graphicType graphic_type（例: "VDU"）
     * @param vduNo VDU 番号（nullable）
     * @param occurredAt 発生日時
     * @param actionType アクション種別（例: "OPEN"）
     * @param pageId ページ ID
     * @param controlId コントロール ID（nullable）
     * @param buttonId ボタン ID（nullable）
     * @param value 数値値（nullable）
     * @throws SQLException DB 操作失敗時
     */
    public void insert(
            int unitNo,
            String graphicType,
            Integer vduNo,
            LocalDateTime occurredAt,
            String actionType,
            String pageId,
            String controlId,
            String buttonId,
            BigDecimal value) throws SQLException {

        try (Connection con = connectionManager.getConnection();
             PreparedStatement ps = con.prepareStatement(SQL)) {

            ps.setInt(1, unitNo);
            ps.setString(2, graphicType);

            if (vduNo != null) {
                ps.setInt(3, vduNo.intValue());
            } else {
                ps.setNull(3, java.sql.Types.INTEGER);
            }

            ps.setTimestamp(4, Timestamp.valueOf(occurredAt));
            ps.setString(5, actionType);
            ps.setString(6, pageId);
            ps.setString(7, controlId);
            ps.setString(8, buttonId);

            if (value != null) {
                ps.setBigDecimal(9, value);
            } else {
                ps.setNull(9, java.sql.Types.NUMERIC);
            }

            ps.executeUpdate();
        }
    }
}