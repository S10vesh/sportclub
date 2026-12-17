package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.*;
import ru.mirea.fitness.domain.AuditEvent;
import java.util.UUID;
public interface AuditRepository extends JpaRepository<AuditEvent,UUID>, JpaSpecificationExecutor<AuditEvent> {}
