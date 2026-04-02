package com.example.testdata.service;

import java.sql.SQLException;
import java.time.LocalDateTime;

import com.example.testdata.config.AppConfig;
import com.example.testdata.repository.AlertCountsPerMinuteRepository;
import com.example.testdata.repository.AlertLogRepository;
import com.example.testdata.repository.OperationLogRepository;

public class TestDataGeneratorService {

    private final AppConfig config;
    private final OperationLogRepository operationLogRepository;
    private final AlertLogRepository alertLogRepository;
    private final AlertCountsPerMinuteRepository alertCountsPerMinuteRepository;

    private LocalDateTime currentTime;
    private int operationSequence = 0;
    private int alertSequence = 0;

    private LocalDateTime currentBucketStart;
    private int currentMinuteAlertCount = 0;

    public TestDataGeneratorService(
            AppConfig config,
            OperationLogRepository operationLogRepository,
            AlertLogRepository alertLogRepository,
            AlertCountsPerMinuteRepository alertCountsPerMinuteRepository) {
        this.config = config;
        this.operationLogRepository = operationLogRepository;
        this.alertLogRepository = alertLogRepository;
        this.alertCountsPerMinuteRepository = alertCountsPerMinuteRepository;

        this.currentTime = LocalDateTime.parse(config.getGeneratorStartDatetime());
        this.currentBucketStart = truncateToMinute(this.currentTime);
    }

    public void generateOnce() {
        currentTime = currentTime.plusSeconds(1);

        try {
            if (config.isOperationEnabled()) {
                generateOperationData();
            }

            if (config.isAlertEnabled()) {
                generateAlertData();
            }

            if (config.isAlertCountsEnabled()) {
                flushMinuteIfNeeded();
            }

            System.out.println("Generated test data at " + currentTime);

        } catch (Exception e) {
            System.err.println("Failed to generate test data at " + currentTime);
            e.printStackTrace();
        }
    }

    private void generateOperationData() throws SQLException {
        int vduNo = (operationSequence % 4) + 1;
        String pageId = pageIdFor(vduNo, operationSequence);

        operationLogRepository.insert(
                config.getGeneratorUnitNo(),
                "VDU",
                Integer.valueOf(vduNo),
                currentTime,
                "OPEN",
                pageId,
                null,
                null,
                null
        );

        operationSequence++;
    }

    private void generateAlertData() throws SQLException {
        // 10秒ごとに警報1件
        if (currentTime.getSecond() % 10 != 0) {
            return;
        }

        int alertNo = ((alertSequence % 5) + 1);
        String alertTag = String.format("test-alert-%04d", Integer.valueOf(alertNo));
        String severity = (alertNo % 2 == 0) ? "warn" : "alert";

        alertLogRepository.insert(
                config.getGeneratorUnitNo(),
                currentTime,
                "OCCUR",
                alertTag,
                "テスト警報" + alertNo,
                "サブ警報" + alertNo,
                severity,
                Integer.valueOf(alertNo),
                true,
                true,
                "red"
        );

        currentMinuteAlertCount++;
        alertSequence++;
    }

    private void flushMinuteIfNeeded() throws SQLException {
        LocalDateTime bucketOfCurrentTime = truncateToMinute(currentTime);

        if (!bucketOfCurrentTime.equals(currentBucketStart)) {
            alertCountsPerMinuteRepository.insert(
                    config.getGeneratorUnitNo(),
                    config.getGeneratorSystemNo(),
                    currentBucketStart,
                    currentMinuteAlertCount
            );

            currentBucketStart = bucketOfCurrentTime;
            currentMinuteAlertCount = 0;
        }
    }

    public void flushOnShutdown() {
        try {
            if (config.isAlertCountsEnabled()) {
                alertCountsPerMinuteRepository.insert(
                        config.getGeneratorUnitNo(),
                        config.getGeneratorSystemNo(),
                        currentBucketStart,
                        currentMinuteAlertCount
                );
            }
        } catch (SQLException e) {
            System.err.println("Failed to flush final alert_counts_per_minute.");
            e.printStackTrace();
        }
    }

    private LocalDateTime truncateToMinute(LocalDateTime dateTime) {
        return dateTime.withSecond(0).withNano(0);
    }

    private String pageIdFor(int vduNo, int seq) {
        switch (vduNo) {
            case 1:
                return (seq % 2 == 0) ? "s1000" : "s1001";
            case 2:
                return (seq % 2 == 0) ? "s1050" : "s1051";
            case 3:
                return (seq % 2 == 0) ? "s1100" : "s1101";
            case 4:
                return (seq % 2 == 0) ? "s1150" : "s1151";
            default:
                return "s1000";
        }
    }
}