package ru.mirea.project.util;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.Properties;
public class DatabaseManager {
    public static Connection getConnection() throws SQLException {
        Properties settings = new Properties();
        Path file = Path.of("database.properties");
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) { settings.load(reader); }
            catch (IOException e) { throw new SQLException("Не удалось прочитать database.properties", e); }
        }
        Properties properties = new Properties();
        properties.setProperty("user", value(settings, "DB_USER", "postgres"));
        properties.setProperty("password", value(settings, "DB_PASSWORD", ""));
        properties.setProperty("connectTimeout", "5");
        properties.setProperty("socketTimeout", "15");
        return DriverManager.getConnection(value(settings, "DB_URL", "jdbc:postgresql://localhost:5432/sportclub"), properties);
    }
    private static String value(Properties settings, String key, String fallback) {
        String env = System.getenv(key);
        return env != null ? env : settings.getProperty(key, fallback);
    }
}
