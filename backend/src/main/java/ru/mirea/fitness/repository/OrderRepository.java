package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.*;
import jakarta.persistence.LockModeType;
import ru.mirea.fitness.domain.MembershipOrder;
import java.time.Instant;
import java.util.*;
public interface OrderRepository extends JpaRepository<MembershipOrder,UUID> {
    Optional<MembershipOrder> findByOwnerIdAndRequestKey(UUID ownerId,UUID requestKey);
    Page<MembershipOrder> findByOwnerId(UUID ownerId,Pageable page);
    long countByOwnerIdAndCreatedAtAfter(UUID ownerId,Instant after);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select o from MembershipOrder o where o.id=:id")
    Optional<MembershipOrder> lockById(@Param("id") UUID id);
}
