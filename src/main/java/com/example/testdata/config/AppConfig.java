package com.example.testdata.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * アプリケーション設定を表すクラス。
 *
 * responsibilities:
 * - リソース `application.properties` から設定値を読み込み、型変換して保持する。
 * - 必須プロパティが欠けている場合は起動時に例外を投げる（fail-fast）。
 *
 * 設定ファイルの主な項目一覧（application.properties）:
 * <pre>
 * db.url = JDBC 接続 URL（例: jdbc:postgresql://localhost:5432/mydb）
 * db.user = DB 接続ユーザ名（例: myuser）
 * db.password = DB 接続パスワード（例: secret）
 * scheduler.interval.millis = スケジューラの実行間隔（ミリ秒、例: 1000）
 * generator.start.datetime = テストデータ生成の開始日時（ISO-8601、例: 2024-01-01T00:00:00）
 * generator.unit.no = 生成対象の unit_no（整数、例: 1）
 * generator.system.no = 生成対象の system_no（整数、例: 1）
 * generator.operation.enabled = 操作ログ生成を有効にするか（true/false、例: true）
 * generator.alert.enabled = 警報ログ生成を有効にするか（true/false、例: true）
 * generator.alert.counts.enabled = 分ごとの警報集計生成を有効にするか（true/false、例: true）
 * generator.interval.random.enabled = インターバルをランダム化するか（true/false、例: false）
 * generator.interval.random.min.millis = ランダム化する最小ミリ秒（例: 500）
 * generator.interval.random.max.millis = ランダム化する最大ミリ秒（例: 1500）
 * generator.operation.patterns.file = 操作ログのパターンファイルパス（例: /path/to/operation-patterns.json）
 * generator.alert.patterns.file = 警報ログのパターンファイルパス（例: /path/to/alert-patterns.json）
 * generator.patterns.watch.interval.seconds = パターンファイル監視間隔（秒、例: 5）
 * </pre>
 *
 * 例外動作:
 * - application.properties が見つからない場合は IOException を投げる。
 * - 必須プロパティが欠けている場合は IllegalArgumentException を投げる。
 * - 型変換（Long/Integer/Boolean）に失敗すると NumberFormatException / IllegalArgumentException になる。
 */
public class AppConfig {

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;
    private final long schedulerIntervalMillis;
    private final String generatorStartDatetime;
    private final int generatorUnitNo;
    private final int generatorSystemNo;
    private final boolean operationEnabled;
    private final boolean alertEnabled;
    private final boolean alertCountsEnabled;

    // ランダム化関連
    private final boolean intervalRandomEnabled;
    private final long intervalRandomMinMillis;
    private final long intervalRandomMaxMillis;

    // 外部パターンファイル（任意）
    private final String operationPatternsFile; // パスまたは null
    private final String alertPatternsFile; // パスまたは null
    private final int patternWatchIntervalSeconds; // ファイル監視間隔（秒、デフォルト 5）

    public AppConfig(
            String dbUrl,
            String dbUser,
            String dbPassword,
            long schedulerIntervalMillis,
            String generatorStartDatetime,
            int generatorUnitNo,
            int generatorSystemNo,
            boolean operationEnabled,
            boolean alertEnabled,
            boolean alertCountsEnabled,
            boolean intervalRandomEnabled,
            long intervalRandomMinMillis,
            long intervalRandomMaxMillis,
            String operationPatternsFile,
            String alertPatternsFile,
            int patternWatchIntervalSeconds) {
        this.dbUrl = dbUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
        this.schedulerIntervalMillis = schedulerIntervalMillis;
        this.generatorStartDatetime = generatorStartDatetime;
        this.generatorUnitNo = generatorUnitNo;
        this.generatorSystemNo = generatorSystemNo;
        this.operationEnabled = operationEnabled;
        this.alertEnabled = alertEnabled;
        this.alertCountsEnabled = alertCountsEnabled;
        this.intervalRandomEnabled = intervalRandomEnabled;
        this.intervalRandomMinMillis = intervalRandomMinMillis;
        this.intervalRandomMaxMillis = intervalRandomMaxMillis;
        this.operationPatternsFile = operationPatternsFile;
        this.alertPatternsFile = alertPatternsFile;
        this.patternWatchIntervalSeconds = patternWatchIntervalSeconds;
    }

    /**
     * application.properties を読み込み、AppConfig を生成して返す。
     *
     * 動作例:
     * - 正常: 正しいプロパティが揃っていれば AppConfig を返す
     * - 異常: プロパティがない/空の場合は IllegalArgumentException
     * - 異常: application.properties が存在しない場合は IOException
     * - 異常: scheduler.interval.millis 等の数値変換に失敗すると NumberFormatException
     *
     * @return AppConfig インスタンス
     * @throws IOException リソース読み込み失敗時（application.properties が見つからない等）
     */
    public static AppConfig load() throws IOException {
        Properties properties = new Properties();

        InputStream in = AppConfig.class.getClassLoader()
                .getResourceAsStream("application.properties");

        if (in == null) {
            throw new IOException("application.properties not found.");
        }

        try {
            properties.load(in);
        } finally {
            in.close();
        }

        String opFile = properties.getProperty("generator.operation.patterns.file", null);
        String alertFile = properties.getProperty("generator.alert.patterns.file", null);
        int watchSec = Integer.parseInt(properties.getProperty("generator.patterns.watch.interval.seconds", "5"));

        return new AppConfig(
                required(properties, "db.url"),
                required(properties, "db.user"),
                required(properties, "db.password"),
                Long.parseLong(required(properties, "scheduler.interval.millis")),
                required(properties, "generator.start.datetime"),
                Integer.parseInt(required(properties, "generator.unit.no")),
                Integer.parseInt(required(properties, "generator.system.no")),
                Boolean.parseBoolean(required(properties, "generator.operation.enabled")),
                Boolean.parseBoolean(required(properties, "generator.alert.enabled")),
                Boolean.parseBoolean(required(properties, "generator.alert.counts.enabled")),
                Boolean.parseBoolean(properties.getProperty("generator.interval.random.enabled", "false")),
                Long.parseLong(properties.getProperty("generator.interval.random.min.millis", "0")),
                Long.parseLong(properties.getProperty("generator.interval.random.max.millis", "0")),
                opFile,
                alertFile,
                watchSec
        );
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Required property is missing: " + key);
        }
        return value.trim();
    }

    /**
     * JDBC 接続 URL を返す。
     * 例: jdbc:postgresql://localhost:5432/mydb
     * @return JDBC URL
     */
    public String getDbUrl() {
        return dbUrl;
    }

    /**
     * DB ユーザ名を返す。例: myuser
     * @return DB ユーザ
     */
    public String getDbUser() {
        return dbUser;
    }

    /**
     * DB パスワードを返す。セキュリティ上の注意: ログ等に平文を出力しないこと
     * @return DB パスワード
     */
    public String getDbPassword() {
        return dbPassword;
    }

    /**
     * スケジューラの実行間隔（ミリ秒）を返す。例: 1000
     * @return 実行間隔（ms）
     */
    public long getSchedulerIntervalMillis() {
        return schedulerIntervalMillis;
    }

    /**
     * テストデータ生成の開始日時（文字列 ISO-8601）を返す。
     * 例: 2024-01-01T00:00:00
     * @return 開始日時（ISO-8601 文字列）
     */
    public String getGeneratorStartDatetime() {
        return generatorStartDatetime;
    }

    /**
     * generator に使用する unit_no を返す。例: 1
     * @return unit_no
     */
    public int getGeneratorUnitNo() {
        return generatorUnitNo;
    }

    /**
     * generator に使用する system_no を返す。例: 1
     * @return system_no
     */
    public int getGeneratorSystemNo() {
        return generatorSystemNo;
    }

    /**
     * 操作ログ生成の有効/無効。例: true
     * @return 操作ログ生成フラグ
     */
    public boolean isOperationEnabled() {
        return operationEnabled;
    }

    /**
     * 警報ログ生成の有効/無効。例: true
     * @return 警報ログ生成フラグ
     */
    public boolean isAlertEnabled() {
        return alertEnabled;
    }

    /**
     * 分ごとの警報集計生成の有効/無効。例: true
     * @return 分集計生成フラグ
     */
    public boolean isAlertCountsEnabled() {
        return alertCountsEnabled;
    }

    // ランダム化設定の getter
    /** インターバルをランダム化するか */
    public boolean isIntervalRandomEnabled() {
        return intervalRandomEnabled;
    }

    /** ランダム化する最小ミリ秒 */
    public long getIntervalRandomMinMillis() {
        return intervalRandomMinMillis;
    }

    /** ランダム化する最大ミリ秒 */
    public long getIntervalRandomMaxMillis() {
        return intervalRandomMaxMillis;
    }

    // 外部パターンファイルの getter
    /**
     * 操作ログのパターン JSON ファイルパス（存在しない場合は null）
     */
    public String getOperationPatternsFile() {
        return operationPatternsFile;
    }

    /**
     * 警報ログのパターン JSON ファイルパス（存在しない場合は null）
     */
    public String getAlertPatternsFile() {
        return alertPatternsFile;
    }

    /**
     * パターンファイル監視の間隔（秒）
     */
    public int getPatternWatchIntervalSeconds() {
        return patternWatchIntervalSeconds;
    }
}