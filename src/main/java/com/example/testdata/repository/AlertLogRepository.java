package com.example.testdata.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

import com.example.testdata.db.ConnectionManager;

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
