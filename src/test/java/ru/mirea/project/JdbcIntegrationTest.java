package ru.mirea.project;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import ru.mirea.project.model.*;
import ru.mirea.project.repository.*;
import ru.mirea.project.service.BookingService;
import java.sql.*;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

// Запускается только для явно указанной тестовой БД; изменения откатываются.
@EnabledIfEnvironmentVariable(named="FITNESS_TEST_DB_URL", matches=".+")
class JdbcIntegrationTest {
    @Test void realPostgresCrudAndForeignKey() throws Exception {
        String user = System.getenv("FITNESS_TEST_DB_USER");
        String password = System.getenv("FITNESS_TEST_DB_PASSWORD");
        assertNotNull(user, "Задайте FITNESS_TEST_DB_USER для отдельной тестовой базы");
        assertNotNull(password, "Задайте FITNESS_TEST_DB_PASSWORD для отдельной тестовой базы");
        try (Connection c = DriverManager.getConnection(System.getenv("FITNESS_TEST_DB_URL"), user, password)) {
            c.setAutoCommit(false);
            try {
                JdbcClientRepository clients = new JdbcClientRepository(c);
                Client client = clients.save(new Client(0, "Тестовый клиент", "123", "test-" + System.nanoTime() + "@example.org"));
                JdbcBookingRepository bookings = new JdbcBookingRepository(c);
                BookingService service = new BookingService(bookings, clients);
                Booking b = service.createBooking(new Booking(0,client.getId(),"Йога","Тестовый тренер",LocalDateTime.now().plusDays(10),BookingStatus.PLANNED,60,"YOGA"));
                assertTrue(b.getId() > 0); assertEquals(client.getId(), service.getById(b.getId()).getClientId());
                b.setCoachName("Другой тренер"); b.setDurationMinutes(90); service.updateBooking(b);
                assertEquals("Другой тренер", service.getById(b.getId()).getCoachName());
                assertEquals(90,service.getById(b.getId()).getDurationMinutes());
                assertFalse(bookings.findByClientId(client.getId()).isEmpty());
                assertThrows(ru.mirea.project.exception.BusinessException.class, () -> clients.deleteById(client.getId()));
                c.rollback();
                Client second = clients.save(new Client(0,"Для удаления","456","delete@example.org"));
                Booking removable = service.createBooking(new Booking(0,second.getId(),"Йога","Тренер",LocalDateTime.now().plusDays(5),BookingStatus.PLANNED,60,"YOGA"));
                assertTrue(service.delete(removable.getId())); assertTrue(bookings.findById(removable.getId()).isEmpty());
                new ru.mirea.project.service.ClientService(clients).deleteClient(second.getId());
                assertTrue(clients.findById(second.getId()).isEmpty());
            } finally { c.rollback(); }
        }
    }
}
