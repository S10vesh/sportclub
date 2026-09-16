package ru.mirea.project.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseManager {
    private static final String URL = "jdbc:postgresql://localhost:5432/fitness_booking";
    private static final String USER = "postgres";
    private static final String PASSWORD = "12345"; // <-- ВПИШИ СЮДА СВОЙ ПАРОЛЬ

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}