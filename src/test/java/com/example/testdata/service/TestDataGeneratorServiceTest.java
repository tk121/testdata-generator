package com.example.testdata.service;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import com.example.testdata.config.AppConfig;
import com.example.testdata.repository.AlertCountsPerMinuteRepository;
import com.example.testdata.repository.AlertLogRepository;
import com.example.testdata.repository.OperationLogRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

public class TestDataGeneratorServiceTest {

    private OperationLogRepository operationLogRepository;
    private AlertLogRepository alertLogRepository;
    private AlertCountsPerMinuteRepository alertCountsPerMinuteRepository;
    private TestDataGeneratorService service;

    @BeforeEach
    public void setup() {
        operationLogRepository = Mockito.mock(OperationLogRepository.class);
        alertLogRepository = Mockito.mock(AlertLogRepository.class);
        alertCountsPerMinuteRepository = Mockito.mock(AlertCountsPerMinuteRepository.class);

        AppConfig config = new AppConfig(
                "jdbc:postgresql://localhost:5432/test",
                "user",
                "pass",
                100L,
                "2024-01-01T00:00:00",
                1,
                1,
                true,
                true,
                true,
                false,
                0L,
                0L,
                null,
                null,
                5
        );

        service = new TestDataGeneratorService(config, operationLogRepository, alertLogRepository, alertCountsPerMinuteRepository);
    }

    @Test
    public void testOperationPatternsFromJson() throws Exception {
        String json = "[\n" +
                "  {\"graphicType\":\"VDU\", \"vduNo\": 1, \"actionType\": \"OPEN\", \"pageId\": \"s1000\"},\n" +
                "  {\"graphicType\":\"VDU\", \"vduNo\": 2, \"actionType\": \"OPEN\", \"pageId\": \"s1050\"}\n" +
                "]";

        service.setOperationPatternsFromJson(json);

        // generateOnce は currentTime を +1s するので 2 回呼べば 2 レコード挿入される
        service.generateOnce();
        service.generateOnce();

        verify(operationLogRepository, times(2)).insert(Mockito.anyInt(), Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    public void testAlertPatternsFromJson() throws Exception {
        String json = "[\n" +
                "  {\"actionType\":\"OCCUR\", \"alertTag\":\"a1\", \"alertName1\":\"n1\", \"alertName2\":\"nn1\", \"alertSeverity\":\"alert\", \"columnNo\":1, \"firsthit\":true, \"flick\":true, \"yokokuColor\":\"red\"},\n" +
                "  {\"actionType\":\"OCCUR\", \"alertTag\":\"a2\", \"alertName1\":\"n2\", \"alertName2\":\"nn2\", \"alertSeverity\":\"warn\", \"columnNo\":2, \"firsthit\":true, \"flick\":true, \"yokokuColor\":\"yellow\"}\n" +
                "]";

        service.setAlertPatternsFromJson(json);

        // currentTime を秒=0 に設定 => generateOnce を 9 回呼んだあと 10 回目に警報が出る
        service.setCurrentTime(LocalDateTime.parse("2024-01-01T00:00:00"));

        for (int i = 0; i < 10; i++) {
            service.generateOnce();
        }

        // 10 秒ごとに 1 件なので 1 回呼ばれる
        verify(alertLogRepository, times(1)).insert(Mockito.anyInt(), Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.any(), Mockito.anyBoolean(), Mockito.anyBoolean(), Mockito.anyString());
    }

    // --- 新規: 例外発生時の振る舞いテスト ---
    @Test
    public void testOperationInsertThrowsSQLExceptionDoesNotPropagate() throws Exception {
        String json = "[ {\"graphicType\":\"VDU\", \"vduNo\": 1, \"actionType\": \"OPEN\", \"pageId\": \"s1000\"} ]";
        service.setOperationPatternsFromJson(json);

        // operationLogRepository.insert が SQLException を投げるように設定（void メソッドの例外スタブ）
        Mockito.doThrow(new SQLException("DB error"))
               .when(operationLogRepository)
               .insert(Mockito.anyInt(), Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any());

        // generateOnce を呼んでも例外は propagate されずテストは継続するはず
        service.generateOnce();

        // insert が呼ばれたことを検証（例外はモック内で発生している）
        verify(operationLogRepository, times(1)).insert(Mockito.anyInt(), Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.anyString(), Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    public void testFlushOnShutdownHandlesSQLException() throws Exception {
        // alertCountsPerMinuteRepository.insert が SQLException を投げるように設定
        Mockito.doThrow(new SQLException("flush error"))
               .when(alertCountsPerMinuteRepository)
               .insert(Mockito.anyInt(), Mockito.anyInt(), Mockito.any(), Mockito.anyInt());

        // flushOnShutdown は内部で例外を捕捉する実装なので、ここでは例外が伝播しないことを確認する
        service.flushOnShutdown();

        // 呼び出しが行われたことを検証
        verify(alertCountsPerMinuteRepository, times(1)).insert(Mockito.anyInt(), Mockito.anyInt(), Mockito.any(), Mockito.anyInt());
    }
}