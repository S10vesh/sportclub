package ru.mirea.project;

import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.mirea.project.exception.BusinessException;
import ru.mirea.project.model.Booking;
import ru.mirea.project.model.BookingStatistics;
import ru.mirea.project.model.BookingStatus;
import ru.mirea.project.model.Client;
import ru.mirea.project.repository.BookingRepository;
import ru.mirea.project.repository.ClientRepository;
import ru.mirea.project.service.BookingService;

class BookingServiceTest {
    private final Map<Long, Booking> data = new HashMap<>();
    private BookingService service;
    @BeforeEach void setup() {
        BookingRepository bookings = (BookingRepository) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{BookingRepository.class}, (p,m,a) -> switch (m.getName()) {
            case "findById" -> Optional.ofNullable(data.get((long)a[0]));
            case "findAll" -> new ArrayList<>(data.values());
            case "save", "update" -> { Booking b = (Booking)a[0]; data.put(b.getId(), b); yield b; }
            case "deleteById" -> data.remove((long)a[0]) != null;
            default -> throw new UnsupportedOperationException(m.getName());
        });
        ClientRepository clients = (ClientRepository) Proxy.newProxyInstance(getClass().getClassLoader(), new Class[]{ClientRepository.class}, (p,m,a) ->
                (long)a[0] == 1 ? Optional.of(new Client(1,"Анна","123","a@example.org")) : Optional.empty());
        service = new BookingService(bookings, clients);
    }
    private Booking future() { return new Booking(1,1,"Йога","Тренер",LocalDateTime.now().plusDays(2),BookingStatus.PLANNED,60,"YOGA"); }
    @Test void createsFutureBooking() { assertEquals(BookingStatus.PLANNED, service.createBooking(future()).getStatus()); }
    @Test void supportsConfirmedAndValidatesTrainingFields() {
        data.put(1L, future()); Booking b = future(); b.setStatus(BookingStatus.CONFIRMED);
        assertEquals(BookingStatus.CONFIRMED, service.updateBooking(b).getStatus());
        assertEquals(1, BookingService.statistics(List.of(b)).confirmed());
        b.setTrainingName(" "); assertThrows(BusinessException.class, () -> service.updateBooking(b));
        b.setTrainingName("Йога"); b.setCategory("x".repeat(41));
        assertThrows(BusinessException.class, () -> service.updateBooking(b));
    }
    @Test void rejectsInvalidDurations() {
        for (int value : new int[]{0, -1, 29, 241, 100000000}) {
            Booking b = future(); b.setDurationMinutes(value); assertThrows(BusinessException.class, () -> service.createBooking(b));
        }
    }
    @Test void rejectsPastAndMissingDates() {
        Booking b = future(); b.setTrainingDate(null); assertThrows(BusinessException.class, () -> service.createBooking(b));
        b.setTrainingDate(LocalDateTime.now().minusDays(1)); assertThrows(BusinessException.class, () -> service.createBooking(b));
    }
    @Test void validatesCoachAndClient() {
        Booking b = future(); b.setCoachName(" "); assertThrows(BusinessException.class, () -> service.createBooking(b));
        b.setCoachName("x".repeat(121)); assertThrows(BusinessException.class, () -> service.createBooking(b));
        b.setCoachName("Тренер"); b.setClientId(999);
        assertThrows(ru.mirea.project.exception.EntityNotFoundException.class, () -> service.createBooking(b));
    }
    @Test void editsAllFieldsAndProtectsCompletedStatus() {
        data.put(1L, future()); Booking edited = future(); edited.setCoachName("Новый тренер"); edited.setDurationMinutes(90);
        assertEquals("Новый тренер", service.updateBooking(edited).getCoachName());
        Booking old = future(); old.setTrainingDate(LocalDateTime.now().minusDays(1)); old.setStatus(BookingStatus.COMPLETED); data.put(1L, old);
        Booking cancelled = future(); cancelled.setStatus(BookingStatus.CANCELLED);
        assertThrows(BusinessException.class, () -> service.updateBooking(cancelled));
    }
    @Test void futureCannotBeCompleted() {
        data.put(1L, future()); Booking b = future(); b.setStatus(BookingStatus.COMPLETED);
        assertThrows(BusinessException.class, () -> service.updateBooking(b));
    }
    @Test void statisticsHandleEmptyAndMixedData() {
        assertEquals(0, BookingService.statistics(List.of()).averageMinutes());
        Booking a = future(), b = future(), c = future(); b.setStatus(BookingStatus.COMPLETED); c.setStatus(BookingStatus.CANCELLED);
        BookingStatistics s = BookingService.statistics(List.of(a,b,c));
        assertEquals(3,s.total()); assertEquals(1,s.planned()); assertEquals(1,s.completed()); assertEquals(1,s.cancelled());
        assertEquals(180,s.totalMinutes()); assertEquals(60,s.averageMinutes());
    }
}
