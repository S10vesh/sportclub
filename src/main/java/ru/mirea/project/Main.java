package ru.mirea.project;

import ru.mirea.project.model.Client;
import ru.mirea.project.model.Booking;
import ru.mirea.project.repository.*;
import ru.mirea.project.util.DatabaseManager;
import java.sql.Connection;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        System.out.println("=== ТЕСТ ПОДКЛЮЧЕНИЯ И РАБОТЫ С БД ===\n");

        try (Connection conn = DatabaseManager.getConnection()) {
            System.out.println("✅ Подключение к БД успешно!\n");

            ClientRepository clientRepo = new JdbcClientRepository(conn);
            BookingRepository bookingRepo = new JdbcBookingRepository(conn);

            System.out.println("--- Все клиенты из БД ---");
            for (Client c : clientRepo.findAll()) {
                System.out.println(c);
            }

            System.out.println("\n--- Все записи на тренировки ---");
            for (Booking b : bookingRepo.findAll()) {
                System.out.println(b);
            }

            System.out.println("\n--- Записи со статусом WAITING ---");
            for (Booking b : bookingRepo.findByStatus("WAITING")) {
                System.out.println(b);
            }

            System.out.println("\n✅ ВСЁ РАБОТАЕТ! Твоя часть готова.");

        } catch (Exception e) {
            System.err.println("❌ ОШИБКА: " + e.getMessage());
            e.printStackTrace();
        }
    }
}