package com.example.testdata;

import com.example.testdata.config.AppConfig;
import com.example.testdata.db.ConnectionManager;
import com.example.testdata.repository.AlertCountsPerMinuteRepository;
import com.example.testdata.repository.AlertLogRepository;
import com.example.testdata.repository.OperationLogRepository;
import com.example.testdata.service.TestDataGeneratorService;
import com.example.testdata.service.TestDataScheduler;

public class Main {

    public static void main(String[] args) {
        try {
            AppConfig config = AppConfig.load();

            ConnectionManager connectionManager = new ConnectionManager(
                    config.getDbUrl(),
                    config.getDbUser(),
                    config.getDbPassword()
            );

            OperationLogRepository operationLogRepository =
                    new OperationLogRepository(connectionManager);

            AlertLogRepository alertLogRepository =
                    new AlertLogRepository(connectionManager);

            AlertCountsPerMinuteRepository alertCountsPerMinuteRepository =
                    new AlertCountsPerMinuteRepository(connectionManager);

            final TestDataGeneratorService generatorService =
                    new TestDataGeneratorService(
                            config,
                            operationLogRepository,
                            alertLogRepository,
                            alertCountsPerMinuteRepository
                    );

            final TestDataScheduler scheduler =
                    new TestDataScheduler(config.getSchedulerIntervalMillis(), generatorService);

            Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                @Override
                public void run() {
                    System.out.println("Shutdown requested. Stopping scheduler...");
                    scheduler.stop();
                }
            }));

            scheduler.start();

            System.out.println("Test data generator started.");
            System.out.println("Press Ctrl+C to stop.");

        } catch (Exception e) {
            System.err.println("Failed to start test data generator.");
            e.printStackTrace();
            System.exit(1);
        }
    }
}