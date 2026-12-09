package dev.stocktokendesk.storage;

import com.mysql.cj.jdbc.MysqlDataSource;

public final class ProjectDatabase {
    public static MysqlDataSource fromEnvironment() {
        MysqlDataSource db = new MysqlDataSource();
        db.setURL(required("CATALOG_DB_URL"));
        db.setUser(required("CATALOG_DB_USER"));
        db.setPassword(required("CATALOG_DB_PASSWORD"));
        return db;
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null) throw new IllegalArgumentException("Missing environment variable " + name);
        return value;
    }
}
