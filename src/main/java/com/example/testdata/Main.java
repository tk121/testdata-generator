package com.example.testdata;

import com.example.testdata.config.AppConfig;
import com.example.testdata.db.ConnectionManager;
import com.example.testdata.repository.AlertCountsPerMinuteRepository;
import com.example.testdata.repository.AlertLogRepository;
import com.example.testdata.repository.OperationLogRepository;
import com.example.testdata.service.PatternFileWatcher;
import com.example.testdata.service.TestDataGeneratorService;
import com.example.testdata.service.TestDataScheduler;

/**
 * アプリケーションのエントリポイント。
 *
 * このクラスは、設定を読み込み、DB接続管理・リポジトリ・サービス・スケジューラを初期化し、
 * 定期的にテストデータを生成するスケジューラを起動します。
 */
public class Main {

    /**
     * プログラムのメインメソッド。
     *
     * 動作:
     * - リソース `application.properties` から設定を読み込む
     * - DB 接続マネージャ、各リポジトリ、テストデータ生成サービス、スケジューラを初期化する
     * - スケジューラを起動し、プロセスが終了するまで待機する（Ctrl+C 等でシャットダウンフックが動作）
     *
     * 引数:
     * - 現在はコマンドライン引数を利用しない（将来の拡張対象）
     *
     * 例（実行例）:
     * - java -jar testdata-generator.jar
     *
     * 例外/終了コード:
     * - application.properties が見つからない、または設定値が不正な場合はエラーメッセージを出力して System.exit(1) で終了する
     * - 起動後のランタイム例外は標準エラーに出力されるが、スケジューラは例外を捕捉して継続する
     *
     * 注意点:
     * - 本メソッドは一切の差分（DB 書き込み等）を直接行わず、全ての副作用は各サービス/リポジトリに委譲する
     *
     * @param args コマンドライン引数（未使用）
     */
    public static void main(String[] args) {
        try {
            // 設定ファイル（application.properties など）からアプリケーション設定を読み込む
            AppConfig config = AppConfig.load();

            // DB接続管理を初期化。ConnectionManager は接続プールなどの管理を行う想定。
            ConnectionManager connectionManager = new ConnectionManager(
                    config.getDbUrl(),
                    config.getDbUser(),
                    config.getDbPassword()
            );

            // 各種リポジトリを生成。これらは DB 操作（INSERT/UPDATE/SELECT）を担当する。
            OperationLogRepository operationLogRepository =
                    new OperationLogRepository(connectionManager);

            AlertLogRepository alertLogRepository =
                    new AlertLogRepository(connectionManager);

            AlertCountsPerMinuteRepository alertCountsPerMinuteRepository =
                    new AlertCountsPerMinuteRepository(connectionManager);

            // テストデータ生成サービスを初期化。
            // このサービスはリポジトリを使って実際に DB にダミーデータを挿入する責務を持つ。
            final TestDataGeneratorService generatorService =
                    new TestDataGeneratorService(
                            config,
                            operationLogRepository,
                            alertLogRepository,
                            alertCountsPerMinuteRepository
                    );

            // スケジューラを初期化。指定間隔で generatorService を実行する。
            // TestDataScheduler のコンストラクタが AppConfig を受け取るように変更されたため、
            // 新しいシグネチャ (AppConfig, long, TestDataGeneratorService) を使用する
            final TestDataScheduler scheduler =
                    new TestDataScheduler(config, config.getSchedulerIntervalMillis(), generatorService);

            final PatternFileWatcher watcher = new PatternFileWatcher(config, generatorService);

            // アプリケーション終了時にスケジューラを確実に停止するためのシャットダウンフックを登録。
            // Ctrl+C（SIGINT）などでプロセスが終了する際に呼ばれる。
            Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                @Override
                public void run() {
                    System.out.println("Shutdown requested. Stopping watcher and scheduler...");
                    watcher.stop();
                    scheduler.stop();
                }
            }));

            // 起動時に watcher を開始（設定されていれば内部で無視される）
            watcher.start();

            // スケジューラを起動して定期処理を開始。
            scheduler.start();

            // 起動メッセージを出力
            System.out.println("Test data generator started.");
            System.out.println("Press Ctrl+C to stop.");

        } catch (Exception e) {
            // 起動処理で例外が発生した場合はエラーメッセージを出力して異常終了する
            System.err.println("Failed to start test data generator.");
            e.printStackTrace();
            System.exit(1);
        }
    }
}