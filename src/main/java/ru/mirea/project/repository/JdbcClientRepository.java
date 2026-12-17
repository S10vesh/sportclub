package ru.mirea.project.repository;
import ru.mirea.project.model.Client;
import java.sql.*;
import java.util.*;

public class JdbcClientRepository implements ClientRepository {
    private final Connection connection;
    public JdbcClientRepository(Connection connection) { this.connection = connection; }
    public List<Client> findAll() { return select(null); }
    public Optional<Client> findById(long id) { return select(id).stream().findFirst(); }
    private List<Client> select(Long id) {
        String sql = "SELECT id, full_name, phone, email, membership_type, active FROM members" + (id == null ? " ORDER BY full_name" : " WHERE id=?");
        try (PreparedStatement s = connection.prepareStatement(sql)) {
            if (id != null) s.setLong(1,id);
            try (ResultSet r = s.executeQuery()) {
                List<Client> result = new ArrayList<>();
                while (r.next()) result.add(new Client(r.getLong("id"),r.getString("full_name"),r.getString("phone"),r.getString("email"),r.getString("membership_type"),r.getBoolean("active")));
                return result;
            }
        } catch (SQLException e) { throw new RuntimeException("Не удалось прочитать клиентов",e); }
    }
    public Client save(Client c) {
        try (PreparedStatement s = connection.prepareStatement("INSERT INTO members(full_name,phone,email,membership_type,active) VALUES (?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)) {
            bind(s,c); s.executeUpdate();
            try (ResultSet keys = s.getGeneratedKeys()) { if (keys.next()) c.setId(keys.getLong(1)); }
            return c;
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState()))
                throw new ru.mirea.project.exception.BusinessException("Клиент с таким телефоном или email уже существует.");
            throw new RuntimeException("Не удалось сохранить клиента",e);
        }
    }
    private void bind(PreparedStatement s, Client c) throws SQLException {
        s.setString(1,c.getFullName()); s.setString(2,c.getPhone()); s.setString(3,c.getEmail()); s.setString(4,c.getMembershipType()); s.setBoolean(5,c.isActive());
    }
    public Client update(Client c) {
        try (PreparedStatement s = connection.prepareStatement("UPDATE members SET full_name=?,phone=?,email=?,membership_type=?,active=? WHERE id=?")) {
            bind(s, c); s.setLong(6, c.getId());
            if (s.executeUpdate() == 0)
                throw new ru.mirea.project.exception.EntityNotFoundException("Клиент уже удалён. Обновите список.");
            return c;
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState()))
                throw new ru.mirea.project.exception.BusinessException("Клиент с таким телефоном или email уже существует.");
            throw new RuntimeException("Не удалось обновить клиента", e);
        }
    }
    public boolean deleteById(long id) {
        try (PreparedStatement s = connection.prepareStatement("DELETE FROM members WHERE id=?")) {
            s.setLong(1,id); return s.executeUpdate() > 0;
        } catch (SQLException e) {
            if ("23503".equals(e.getSQLState()))
                throw new ru.mirea.project.exception.BusinessException("У клиента есть записи на тренировки. Сначала удалите эти записи, затем удалите клиента.");
            throw new RuntimeException("Не удалось удалить клиента",e);
        }
    }
}
