package com.example.testdata.service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class TestDataScheduler {

    private final long intervalMillis;
    private final TestDataGeneratorService generatorService;
    private final ScheduledExecutorService executorService;

    public TestDataScheduler(long intervalMillis, TestDataGeneratorService generatorService) {
        this.intervalMillis = intervalMillis;
        this.generatorService = generatorService;
        this.executorService = Executors.newSingleThreadScheduledExecutor();
    }

    public void start() {
        executorService.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                try {
                    generatorService.generateOnce();
                } catch (Exception e) {
                    System.err.println("Unexpected scheduler error.");
                    e.printStackTrace();
                }
            }
        }, 0L, intervalMillis, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        generatorService.flushOnShutdown();

        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}