package com.example.testdata.service;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.io.IOException;
import java.io.InputStream;

import com.example.testdata.config.AppConfig;
import com.example.testdata.repository.AlertCountsPerMinuteRepository;
import com.example.testdata.repository.AlertLogRepository;
import com.example.testdata.repository.OperationLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * テストデータを生成するサービス。
 *
 * 動作概要:
 * - 内部的に保持する時刻を 1 秒ずつ進めながら、条件に応じて各種リポジトリへ挿入を行う。
 * - 警報系の集計は 1 分単位でバケット化しており、バケットが変わったタイミングで集計値を DB に書き込む。
 * - 固定パターンを事前に設定すると、それらを順番にループして挿入するモードが利用できる。
 *
 * 主要フィールド:
 * - currentTime: 現在の生成時刻（config の generator.start.datetime から開始）
 * - operationSequence / alertSequence: 生成パターン用のシーケンス（従来ロジック）
 * - currentBucketStart / currentMinuteAlertCount: 分ごとのアラート集計管理
 */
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

    // --- 固定パターン関連 ---
    private final List<OperationPattern> operationPatterns = new ArrayList<>();
    private int operationPatternIndex = 0;

    private final List<AlertPattern> alertPatterns = new ArrayList<>();
    private int alertPatternIndex = 0;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public TestDataGeneratorService(
            AppConfig config,
            OperationLogRepository operationLogRepository,
            AlertLogRepository alertLogRepository,
            AlertCountsPerMinuteRepository alertCountsPerMinuteRepository) {
        this.config = config;
        this.operationLogRepository = operationLogRepository;
        this.alertLogRepository = alertLogRepository;
        this.alertCountsPerMinuteRepository = alertCountsPerMinuteRepository;

        // 開始時刻を設定し、分バケットの開始を決定
        this.currentTime = LocalDateTime.parse(config.getGeneratorStartDatetime());
        this.currentBucketStart = truncateToMinute(this.currentTime);
    }

    /**
     * 事前に用意した操作ログの固定パターンを設定する。
     * パターンが空でなければ、generateOperationData はパターンを順番に使用する。
     *
     * @param patterns OperationPattern のリスト（null は無視される）
     */
    public void setOperationPatterns(List<OperationPattern> patterns) {
        this.operationPatterns.clear();
        if (patterns != null) {
            this.operationPatterns.addAll(patterns);
        }
        this.operationPatternIndex = 0;
    }

    /**
     * 事前に用意した警報ログの固定パターンを設定する。
     * パターンが空でなければ、generateAlertData はパターンを順番に使用する。
     *
     * @param patterns AlertPattern のリスト（null は無視される）
     */
    public void setAlertPatterns(List<AlertPattern> patterns) {
        this.alertPatterns.clear();
        if (patterns != null) {
            this.alertPatterns.addAll(patterns);
        }
        this.alertPatternIndex = 0;
    }

    /**
     * 簡易的なデフォルトパターンをロードするユーティリティ（サンプル用途）。
     * 実運用では設定ファイルや外部ソースから読み込むことを推奨。
     */
    public void loadDefaultPatterns() {
        // operation patterns
        List<OperationPattern> ops = new ArrayList<>();
        ops.add(new OperationPattern("VDU", 1, "OPEN", "s1000", null, null, null));
        ops.add(new OperationPattern("VDU", 2, "OPEN", "s1050", null, null, null));
        ops.add(new OperationPattern("VDU", 3, "OPEN", "s1100", null, null, null));
        ops.add(new OperationPattern("VDU", 4, "OPEN", "s1150", null, null, null));
        setOperationPatterns(ops);

        // alert patterns
        List<AlertPattern> alerts = new ArrayList<>();
        alerts.add(new AlertPattern("OCCUR", "test-alert-0001", "テスト警報1", "サブ警報1", "alert", 1, true, true, "red"));
        alerts.add(new AlertPattern("OCCUR", "test-alert-0002", "テスト警報2", "サブ警報2", "warn", 2, true, true, "yellow"));
        alerts.add(new AlertPattern("OCCUR", "test-alert-0003", "テスト警報3", "サブ警報3", "alert", 3, true, true, "red"));
        setAlertPatterns(alerts);
    }

    /**
     * 1 回分のデータ生成処理。
     * - currentTime を 1 秒進める
     * - 各種生成フラグにしたがって generateOperationData / generateAlertData を呼ぶ
     * - 分集計を必要に応じてフラッシュする
     * - 例外は内部で捕捉して標準エラーへ出力する（継続運転を想定）
     *
     * 例外:
     * - 各リポジトリの insert で SQLException が発生した場合は内部で捕捉して標準エラー出力に記録する。
     */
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

    /**
     * 操作ログを 1 件生成して挿入する。
     * - operationPatterns が設定されている場合はその順にループして使用する
     * - 未設定の場合は従来のシンプルロジックで生成する
     *
     * 例:
     * - unitNo=1, graphicType="VDU", vduNo=2, occurredAt=2024-01-01T00:00:01, actionType="OPEN", pageId="s1050"
     *
     * 例外:
     * - DB 挿入に失敗すると SQLException を投げる（呼び出し元は generateOnce で捕捉）
     */
    private void generateOperationData() throws SQLException {
        if (!operationPatterns.isEmpty()) {
            OperationPattern p = operationPatterns.get(operationPatternIndex);
            operationLogRepository.insert(
                    config.getGeneratorUnitNo(),
                    p.graphicType,
                    p.vduNo,
                    currentTime,
                    p.actionType,
                    p.pageId,
                    p.controlId,
                    p.buttonId,
                    p.value
            );

            operationPatternIndex = (operationPatternIndex + 1) % operationPatterns.size();
            return;
        }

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

    /**
     * 警報ログを生成する。
     * - alertPatterns が設定されている場合はその順にループして使用する
     * - 未設定の場合は従来のシンプルロジックで生成する
     * - この実装では 10 秒ごとに 1 件の警報を発生させる
     *
     * 例外:
     * - DB 挿入に失敗すると SQLException を投げる（呼び出し元は generateOnce で捕捉）
     */
    private void generateAlertData() throws SQLException {
        // 10秒ごとに警報1件
        if (currentTime.getSecond() % 10 != 0) {
            return;
        }

        if (!alertPatterns.isEmpty()) {
            AlertPattern p = alertPatterns.get(alertPatternIndex);

            alertLogRepository.insert(
                    config.getGeneratorUnitNo(),
                    currentTime,
                    p.actionType,
                    p.alertTag,
                    p.alertName1,
                    p.alertName2,
                    p.alertSeverity,
                    p.columnNo,
                    p.firsthit,
                    p.flick,
                    p.yokokuColor
            );

            currentMinuteAlertCount++;
            alertPatternIndex = (alertPatternIndex + 1) % alertPatterns.size();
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

    /**
     * 現在時刻が次の分に進んでいたら、前バケットの集計を DB に挿入してリセットする。
     *
     * 例外:
     * - DB 挿入に失敗すると SQLException を投げる（呼び出し元は generateOnce で捕捉）
     */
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

    /**
     * シャットダウン時に残っている分集計を強制フラッシュする。
     * - 呼び出し側はこのメソッドにより SQLException が発生する可能性を考慮する必要がある
     */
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

    /**
     * テスト用: internal currentTime を強制的に設定する
     * @param dateTime 新しい currentTime
     */
    public void setCurrentTime(LocalDateTime dateTime) {
        this.currentTime = dateTime;
        this.currentBucketStart = truncateToMinute(dateTime);
    }

    /**
     * JSON 文字列から OperationPattern の配列をパースして設定する。
     * 例: [{"graphicType":"VDU","vduNo":1,"actionType":"OPEN","pageId":"s1000"}]
     *
     * @param json JSON 文字列
     * @throws IOException パース失敗時
     */
    public void setOperationPatternsFromJson(String json) throws IOException {
        OperationPattern[] arr = objectMapper.readValue(json, OperationPattern[].class);
        setOperationPatterns(Arrays.asList(arr));
    }

    /**
     * JSON 文字列から AlertPattern の配列をパースして設定する。
     * 例: [{"actionType":"OCCUR","alertTag":"a1","alertName1":"n1"}]
     *
     * @param json JSON 文字列
     * @throws IOException パース失敗時
     */
    public void setAlertPatternsFromJson(String json) throws IOException {
        AlertPattern[] arr = objectMapper.readValue(json, AlertPattern[].class);
        setAlertPatterns(Arrays.asList(arr));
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

    // --- 固定パターン用の簡易 POJO ---
    /**
     * Operation ログの固定パターン定義
     */
    public static class OperationPattern {
        public final String graphicType;
        public final Integer vduNo; // nullable
        public final String actionType;
        public final String pageId;
        public final String controlId;
        public final String buttonId;
        public final BigDecimal value; // nullable

        @JsonCreator
        public OperationPattern(
                @JsonProperty("graphicType") String graphicType,
                @JsonProperty("vduNo") Integer vduNo,
                @JsonProperty("actionType") String actionType,
                @JsonProperty("pageId") String pageId,
                @JsonProperty("controlId") String controlId,
                @JsonProperty("buttonId") String buttonId,
                @JsonProperty("value") BigDecimal value) {
            this.graphicType = graphicType;
            this.vduNo = vduNo;
            this.actionType = actionType;
            this.pageId = pageId;
            this.controlId = controlId;
            this.buttonId = buttonId;
            this.value = value;
        }
    }

    /**
     * Alert ログの固定パターン定義
     */
    public static class AlertPattern {
        public final String actionType;
        public final String alertTag;
        public final String alertName1;
        public final String alertName2;
        public final String alertSeverity;
        public final Integer columnNo; // nullable
        public final boolean firsthit;
        public final boolean flick;
        public final String yokokuColor;

        @JsonCreator
        public AlertPattern(
                @JsonProperty("actionType") String actionType,
                @JsonProperty("alertTag") String alertTag,
                @JsonProperty("alertName1") String alertName1,
                @JsonProperty("alertName2") String alertName2,
                @JsonProperty("alertSeverity") String alertSeverity,
                @JsonProperty("columnNo") Integer columnNo,
                @JsonProperty("firsthit") boolean firsthit,
                @JsonProperty("flick") boolean flick,
                @JsonProperty("yokokuColor") String yokokuColor) {
            this.actionType = actionType;
            this.alertTag = alertTag;
            this.alertName1 = alertName1;
            this.alertName2 = alertName2;
            this.alertSeverity = alertSeverity;
            this.columnNo = columnNo;
            this.firsthit = firsthit;
            this.flick = flick;
            this.yokokuColor = yokokuColor;
        }
    }
}
