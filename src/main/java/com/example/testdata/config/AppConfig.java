package com.example.testdata.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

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
            boolean alertCountsEnabled) {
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
    }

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
                Boolean.parseBoolean(required(properties, "generator.alert.counts.enabled"))
        );
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Required property is missing: " + key);
        }
        return value.trim();
    }

    public String getDbUrl() {
        return dbUrl;
    }

    public String getDbUser() {
        return dbUser;
    }

    public String getDbPassword() {
        return dbPassword;
    }

    public long getSchedulerIntervalMillis() {
        return schedulerIntervalMillis;
    }

    public String getGeneratorStartDatetime() {
        return generatorStartDatetime;
    }

    public int getGeneratorUnitNo() {
        return generatorUnitNo;
    }

    public int getGeneratorSystemNo() {
        return generatorSystemNo;
    }

    public boolean isOperationEnabled() {
        return operationEnabled;
    }

    public boolean isAlertEnabled() {
        return alertEnabled;
    }

    public boolean isAlertCountsEnabled() {
        return alertCountsEnabled;
    }
}