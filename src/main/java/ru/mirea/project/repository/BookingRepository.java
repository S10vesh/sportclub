package ru.mirea.project.repository;

import ru.mirea.project.model.Booking;
import java.util.List;
import java.util.Optional;

public interface BookingRepository {
    Booking save(Booking booking);
    Optional<Booking> findById(long id);
    List<Booking> findAll();
    Booking update(Booking booking);
    boolean deleteById(long id);
    List<Booking> findByClientId(long clientId);
}
