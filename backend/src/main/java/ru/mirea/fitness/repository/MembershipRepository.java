package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import ru.mirea.fitness.domain.ClientMembership;
import java.time.Instant;
import java.util.*;
public interface MembershipRepository extends JpaRepository<ClientMembership,UUID> {
    List<ClientMembership> findByOwnerIdOrderByStartsAtDesc(UUID ownerId);
    boolean existsByOrderId(UUID orderId);
    @Query("select max(m.expiresAt) from ClientMembership m where m.member.id=:memberId")
    Optional<Instant> latestExpiry(@Param("memberId") Long memberId);
}
