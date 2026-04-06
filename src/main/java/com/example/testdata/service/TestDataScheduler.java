package com.example.testdata.service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import com.example.testdata.config.AppConfig;

/**
 * 定期的に TestDataGeneratorService.generateOnce を実行するスケジューラ。
 *
 * - start(): 指定間隔でジョブをスケジュールする
 * - stop(): シャットダウン処理（最終フラッシュ呼び出し + Executor の停止）
 */
public class TestDataScheduler {

    private final AppConfig config;
    private final long intervalMillis;
    private final TestDataGeneratorService generatorService;
    private final ScheduledExecutorService executorService;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public TestDataScheduler(AppConfig config, long intervalMillis, TestDataGeneratorService generatorService) {
        this.config = config;
        this.intervalMillis = intervalMillis;
        this.generatorService = generatorService;
        this.executorService = Executors.newSingleThreadScheduledExecutor();
    }

    /**
     * スケジューラを起動する。
     * - config.isIntervalRandomEnabled() が true の場合は毎回ランダムな遅延を使用する
     * - バックグラウンドスレッドでループし、各ループ後に sleep する方式をとる
     */
    public void start() {
        if (!running.compareAndSet(false, true)) {
            return; // すでに起動している
        }

        executorService.submit(new Runnable() {
            @Override
            public void run() {
                while (running.get()) {
                    try {
                        generatorService.generateOnce();
                    } catch (Exception e) {
                        System.err.println("Unexpected scheduler error.");
                        e.printStackTrace();
                    }

                    long wait = intervalMillis;
                    if (config.isIntervalRandomEnabled()) {
                        long min = config.getIntervalRandomMinMillis();
                        long max = config.getIntervalRandomMaxMillis();
                        if (max < min) {
                            long t = min; min = max; max = t;
                        }
                        if (max == min) {
                            wait = min;
                        } else {
                            wait = min + (long) (Math.random() * (max - min));
                        }
                    }

                    try {
                        Thread.sleep(wait);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        });
    }

    /**
     * スケジューラを停止する。呼び出すと先に generatorService.flushOnShutdown() を呼び、
     * ExecutorService のシャットダウンを行う（最大 5 秒待機）。
     */
    public void stop() {
        running.set(false);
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