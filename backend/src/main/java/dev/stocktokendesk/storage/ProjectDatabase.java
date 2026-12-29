package dev.stocktokendesk.storage;

import com.mysql.cj.jdbc.MysqlDataSource;

public final class ProjectDatabase {
    private static final String DB_URL = "CATALOG_DB_URL";
    private static final String DB_USER = "CATALOG_DB_USER";
    private static final String DB_PASSWORD = "CATALOG_DB_PASSWORD";

    public static MysqlDataSource fromEnvironment() {
        MysqlDataSource db = new MysqlDataSource();
        db.setURL(required(DB_URL));
        db.setUser(required(DB_USER));
        db.setPassword(required(DB_PASSWORD));
        return db;
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null) throw new IllegalArgumentException(StorageMessages.MISSING_ENVIRONMENT_VARIABLE_PREFIX + name);
        return value;
    }
}
