package com.example.testdata.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.FileTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.example.testdata.config.AppConfig;

/**
 * 外部 JSON パターンファイルを定期ポーリングして変更があれば TestDataGeneratorService に再読み込みを行うユーティリティ。
 *
 * 実装はシンプルなポーリング方式（ファイルの最終更新時刻を比較）を採用しています。
 */
public class PatternFileWatcher {

    private final AppConfig config;
    private final TestDataGeneratorService generatorService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private volatile boolean running = false;
    private volatile FileTime lastOpTime = null;
    private volatile FileTime lastAlertTime = null;

    public PatternFileWatcher(AppConfig config, TestDataGeneratorService generatorService) {
        this.config = config;
        this.generatorService = generatorService;
    }

    /**
     * 監視を開始する。既に設定されたファイルパスが null の場合は無視する。
     */
    public void start() {
        if (running) return;
        running = true;

        // 初回は即時チェックして読み込む
        executor.submit(new Runnable() {
            @Override
            public void run() {
                try {
                    checkOnce();
                    while (running) {
                        try {
                            TimeUnit.SECONDS.sleep(Math.max(1, config.getPatternWatchIntervalSeconds()));
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                        checkOnce();
                    }
                } finally {
                    // noop
                }
            }
        });
    }

    /**
     * 監視を停止する。
     */
    public void stop() {
        running = false;
        executor.shutdownNow();
        try {
            executor.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 単発チェック（テストや初回読み込みで利用）
     */
    public void checkOnce() {
        String opPath = config.getOperationPatternsFile();
        String alertPath = config.getAlertPatternsFile();

        if (opPath != null && !opPath.trim().isEmpty()) {
            checkAndLoadOp(opPath);
        }
        if (alertPath != null && !alertPath.trim().isEmpty()) {
            checkAndLoadAlert(alertPath);
        }
    }

    private void checkAndLoadOp(String filePath) {
        Path p = Paths.get(filePath);
        try {
            if (!Files.exists(p)) return;
            FileTime ft = Files.getLastModifiedTime(p);
            if (lastOpTime == null || ft.compareTo(lastOpTime) > 0) {
                // 読み込み
                String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                try {
                    generatorService.setOperationPatternsFromJson(content);
                    lastOpTime = ft;
                    System.out.println("Loaded operation patterns from " + filePath);
                } catch (IOException e) {
                    System.err.println("Failed to parse operation patterns file: " + filePath);
                    e.printStackTrace();
                }
            }
        } catch (IOException e) {
            System.err.println("Failed to read operation patterns file: " + filePath);
            e.printStackTrace();
        }
    }

    private void checkAndLoadAlert(String filePath) {
        Path p = Paths.get(filePath);
        try {
            if (!Files.exists(p)) return;
            FileTime ft = Files.getLastModifiedTime(p);
            if (lastAlertTime == null || ft.compareTo(lastAlertTime) > 0) {
                String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                try {
                    generatorService.setAlertPatternsFromJson(content);
                    lastAlertTime = ft;
                    System.out.println("Loaded alert patterns from " + filePath);
                } catch (IOException e) {
                    System.err.println("Failed to parse alert patterns file: " + filePath);
                    e.printStackTrace();
                }
            }
        } catch (IOException e) {
            System.err.println("Failed to read alert patterns file: " + filePath);
            e.printStackTrace();
        }
    }
}
