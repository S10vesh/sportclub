package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.fitness.domain.BookingNote;
import java.util.*;
public interface NoteRepository extends JpaRepository<BookingNote,UUID> {
    List<BookingNote> findByBookingIdOrderByPinnedDescCreatedAtDesc(UUID bookingId);
    void deleteByBookingId(UUID bookingId);
}
