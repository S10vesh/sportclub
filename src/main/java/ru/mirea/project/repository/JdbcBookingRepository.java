package ru.mirea.project.repository;

import ru.mirea.project.model.Booking;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcBookingRepository implements BookingRepository {
    private final Connection connection;

    public JdbcBookingRepository(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Booking save(Booking b) {
        String sql = "INSERT INTO bookings (client_id, coach_name, training_date, status, price) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, b.getClientId());
            stmt.setString(2, b.getCoachName());
            stmt.setTimestamp(3, Timestamp.valueOf(b.getTrainingDate()));
            stmt.setString(4, b.getStatus());
            stmt.setDouble(5, b.getPrice());
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) b.setId(keys.getInt(1));
            }
            return b;
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка сохранения записи: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Booking> findById(int id) {
        String sql = "SELECT id, client_id, coach_name, training_date, status, price FROM bookings WHERE id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return Optional.of(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка поиска записи: " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    @Override
    public List<Booking> findAll() {
        List<Booking> list = new ArrayList<>();
        String sql = "SELECT id, client_id, coach_name, training_date, status, price FROM bookings";
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) list.add(mapRow(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка чтения записей: " + e.getMessage(), e);
        }
        return list;
    }

    @Override
    public Booking update(Booking b) {
        String sql = "UPDATE bookings SET client_id=?, coach_name=?, training_date=?, status=?, price=? WHERE id=?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, b.getClientId());
            stmt.setString(2, b.getCoachName());
            stmt.setTimestamp(3, Timestamp.valueOf(b.getTrainingDate()));
            stmt.setString(4, b.getStatus());
            stmt.setDouble(5, b.getPrice());
            stmt.setInt(6, b.getId());
            stmt.executeUpdate();
            return b;
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка обновления: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteById(int id) {
        String sql = "DELETE FROM bookings WHERE id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка удаления: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Booking> findByClientId(int clientId) {
        List<Booking> list = new ArrayList<>();
        String sql = "SELECT id, client_id, coach_name, training_date, status, price FROM bookings WHERE client_id = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, clientId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка поиска: " + e.getMessage(), e);
        }
        return list;
    }

    @Override
    public List<Booking> findByStatus(String status) {
        List<Booking> list = new ArrayList<>();
        String sql = "SELECT id, client_id, coach_name, training_date, status, price FROM bookings WHERE status = ?";
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setString(1, status);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Ошибка поиска: " + e.getMessage(), e);
        }
        return list;
    }

    private Booking mapRow(ResultSet rs) throws SQLException {
        return new Booking(
            rs.getInt("id"), rs.getInt("client_id"), rs.getString("coach_name"),
            rs.getTimestamp("training_date").toLocalDateTime(), rs.getString("status"), rs.getDouble("price")
        );
    }
}