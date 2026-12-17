package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import ru.mirea.fitness.domain.*;
import java.util.*;
public interface UserRepository extends JpaRepository<UserAccount,UUID> {
    Optional<UserAccount> findByEmail(String email);
    Optional<UserAccount> findByMemberUuid(UUID uuid);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select u from UserAccount u where u.email=:email")
    Optional<UserAccount> lockByEmail(@Param("email") String email);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select u from UserAccount u where u.id=:id")
    Optional<UserAccount> lockById(@Param("id") UUID id);
}
