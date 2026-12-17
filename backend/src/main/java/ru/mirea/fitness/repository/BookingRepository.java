package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.*;
import ru.mirea.fitness.domain.Booking;
import java.util.*;
public interface BookingRepository extends JpaRepository<Booking,UUID>, JpaSpecificationExecutor<Booking> {
    Optional<Booking> findByCode(String code);
}
