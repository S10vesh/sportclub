package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import ru.mirea.fitness.domain.ImportPreview;
import java.util.*;
public interface ImportRepository extends JpaRepository<ImportPreview,UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select p from ImportPreview p where p.id=:id")
    Optional<ImportPreview> lockById(@Param("id") UUID id);
}
