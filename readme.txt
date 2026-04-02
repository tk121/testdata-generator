ビルド方法
mvn clean package

成功すると target 配下に jar ができます。

環境によっては

testdata-generator-1.0.0.jar
original-testdata-generator-1.0.0.jar

の2つが出ることがあります。
original- が付いていない方を使います。

実行方法
java -jar target/testdata-generator-1.0.0.jar

停止は
Ctrl + C

すぐ入れた方がよい改善点

最初の動作確認後にやるとよいのはこのあたりです。

System.out.println をやめて SLF4J + Log4j2 にする
application.properties を jar 外に置けるようにする
operation_log の OPEN だけでなく CLICK や INPUT も出す
alert_log の OCCUR だけでなく CHANGE / RECOVER も出す
二重起動防止のために ロックファイル か PID管理 を入れる