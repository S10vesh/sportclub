package ru.mirea.project.service;
import ru.mirea.project.exception.*;
import ru.mirea.project.model.*;
import ru.mirea.project.repository.*;
import java.time.LocalDateTime;
import java.util.List;

public class BookingService {
    private final BookingRepository bookings;
    private final ClientRepository clients;
    public BookingService(BookingRepository bookings, ClientRepository clients) {
        this.bookings = bookings; this.clients = clients;
    }
    public Booking createBooking(Booking booking) {
        validate(booking);
        if (booking.getTrainingDate().isBefore(LocalDateTime.now()))
            throw new BusinessException("Нельзя записаться на прошедшую дату и время.");
        booking.setStatus(BookingStatus.PLANNED);
        return bookings.save(booking);
    }
    public Booking updateBooking(Booking booking) {
        Booking old = getById(booking.getId());
        validate(booking);
        if (old.getStatus() == BookingStatus.COMPLETED && booking.getStatus() != BookingStatus.COMPLETED)
            throw new BusinessException("Завершённую тренировку нельзя отменить или вернуть в план.");
        boolean scheduled = booking.getStatus() == BookingStatus.PLANNED || booking.getStatus() == BookingStatus.CONFIRMED;
        if (scheduled && booking.getTrainingDate().isBefore(LocalDateTime.now())
                && (!booking.getTrainingDate().equals(old.getTrainingDate()) || old.getStatus() == BookingStatus.CANCELLED))
            throw new BusinessException("Нельзя перенести тренировку на прошедшее время.");
        return bookings.update(booking);
    }
    private void validate(Booking b) {
        b.setTrainingName(required(b.getTrainingName(), "Название тренировки", 120));
        b.setCoachName(required(b.getCoachName(), "Имя тренера", 120));
        b.setCategory(required(b.getCategory(), "Категория", 40));
        if (b.getDurationMinutes() < 30 || b.getDurationMinutes() > 240)
            throw new BusinessException("Длительность должна быть от 30 до 240 минут.");
        if (b.getTrainingDate() == null || b.getTrainingDate().getYear() < 1900 || b.getTrainingDate().getYear() > 2100)
            throw new BusinessException("Укажите дату тренировки в пределах 1900–2100 годов.");
        if (b.getStatus() == null) throw new BusinessException("Выберите статус тренировки.");
        if (b.getStatus() == BookingStatus.COMPLETED && b.getTrainingDate().plusMinutes(b.getDurationMinutes()).isAfter(LocalDateTime.now()))
            throw new BusinessException("Нельзя завершить тренировку до окончания её времени.");
        clients.findById(b.getClientId()).orElseThrow(() -> new EntityNotFoundException("Клиент не найден. Обновите данные."));
    }
    private String required(String text, String field, int max) {
        if (text == null || text.isBlank() || text.trim().length() > max)
            throw new BusinessException(field + ": введите от 1 до " + max + " символов.");
        return text.trim();
    }
    public List<Booking> getAll() { return bookings.findAll(); }
    public Booking getById(long id) { return bookings.findById(id).orElseThrow(() -> new EntityNotFoundException("Запись не найдена. Обновите данные.")); }
    public boolean delete(long id) { getById(id); return bookings.deleteById(id); }
    public static BookingStatistics statistics(List<Booking> rows) {
        return new BookingStatistics(rows.size(),
                rows.stream().filter(b -> b.getStatus() == BookingStatus.PLANNED).count(),
                rows.stream().filter(b -> b.getStatus() == BookingStatus.CONFIRMED).count(),
                rows.stream().filter(b -> b.getStatus() == BookingStatus.COMPLETED).count(),
                rows.stream().filter(b -> b.getStatus() == BookingStatus.CANCELLED).count(),
                rows.stream().mapToLong(Booking::getDurationMinutes).sum(),
                rows.stream().mapToInt(Booking::getDurationMinutes).average().orElse(0));
    }
}
