package ru.mirea.project.repository;
import ru.mirea.project.model.*;
import ru.mirea.project.exception.EntityNotFoundException;
import java.sql.*;
import java.util.*;

public class JdbcBookingRepository implements BookingRepository {
    private final Connection connection;
    private static final String COLUMNS = "id, member_id, training_name, trainer_name, training_date, start_time, duration_minutes, status, category";
    public JdbcBookingRepository(Connection connection) { this.connection = connection; }
    public Booking save(Booking b) {
        String sql = "INSERT INTO training_registrations (member_id, training_name, trainer_name, training_date, start_time, duration_minutes, status, category) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement s = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(s,b); s.executeUpdate();
            try (ResultSet keys = s.getGeneratedKeys()) { if (keys.next()) b.setId(keys.getLong(1)); }
            return b;
        } catch (SQLException e) { throw new RuntimeException("Не удалось сохранить запись",e); }
    }
    public Booking update(Booking b) {
        String sql = "UPDATE training_registrations SET member_id=?, training_name=?, trainer_name=?, training_date=?, start_time=?, duration_minutes=?, status=?, category=? WHERE id=?";
        try (PreparedStatement s = connection.prepareStatement(sql)) {
            bind(s,b); s.setLong(9,b.getId());
            if (s.executeUpdate() == 0) throw new EntityNotFoundException("Запись уже удалена. Обновите таблицу.");
            return b;
        } catch (SQLException e) { throw new RuntimeException("Не удалось изменить запись",e); }
    }
    private void bind(PreparedStatement s, Booking b) throws SQLException {
        s.setLong(1,b.getClientId()); s.setString(2,b.getTrainingName()); s.setString(3,b.getCoachName());
        s.setObject(4,b.getTrainingDate().toLocalDate()); s.setObject(5,b.getTrainingDate().toLocalTime());
        s.setInt(6,b.getDurationMinutes()); s.setString(7,b.getStatus().name()); s.setString(8,b.getCategory());
    }
    public Optional<Booking> findById(long id) { return select(" WHERE id=?",id).stream().findFirst(); }
    public List<Booking> findAll() { return select(" ORDER BY training_date, start_time, id",null); }
    public List<Booking> findByClientId(long id) { return select(" WHERE member_id=?",id); }
    private List<Booking> select(String suffix, Object parameter) {
        try (PreparedStatement s = connection.prepareStatement("SELECT " + COLUMNS + " FROM training_registrations" + suffix)) {
            if (parameter != null) s.setObject(1,parameter);
            try (ResultSet r = s.executeQuery()) {
                List<Booking> result = new ArrayList<>();
                while (r.next()) result.add(new Booking(r.getLong("id"),r.getLong("member_id"),r.getString("training_name"),r.getString("trainer_name"),
                        r.getDate("training_date").toLocalDate().atTime(r.getTime("start_time").toLocalTime()),
                        BookingStatus.valueOf(r.getString("status")),r.getInt("duration_minutes"),r.getString("category")));
                return result;
            }
        } catch (SQLException e) { throw new RuntimeException("Не удалось прочитать записи",e); }
    }
    public boolean deleteById(long id) {
        try (PreparedStatement s = connection.prepareStatement("DELETE FROM training_registrations WHERE id=?")) {
            s.setLong(1,id); return s.executeUpdate() > 0;
        } catch (SQLException e) { throw new RuntimeException("Не удалось удалить запись",e); }
    }
}
