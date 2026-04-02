package com.example.testdata.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;

import com.example.testdata.db.ConnectionManager;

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