package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import ru.mirea.fitness.domain.RefreshSession;
import java.util.*;
public interface RefreshRepository extends JpaRepository<RefreshSession,UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select s from RefreshSession s where s.tokenHash=:hash")
    Optional<RefreshSession> lockByHash(@Param("hash") String hash);
    @Modifying @Query("update RefreshSession s set s.revoked=true where s.user.id=:id")
    int revokeAll(@Param("id") UUID id);
}
