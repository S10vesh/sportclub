package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.*;
import ru.mirea.fitness.domain.Member;
import java.util.*;
public interface MemberRepository extends JpaRepository<Member,Long>, JpaSpecificationExecutor<Member> {
    boolean existsByEmail(String email);
    boolean existsByPhone(String phone);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select m from Member m where m.id=:id")
    Optional<Member> lockById(@org.springframework.data.repository.query.Param("id") Long id);
    Optional<Member> findByUuid(UUID uuid);
}
