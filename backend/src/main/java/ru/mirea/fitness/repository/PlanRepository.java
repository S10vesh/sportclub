package ru.mirea.fitness.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.fitness.domain.MembershipPlan;
import java.util.*;
public interface PlanRepository extends JpaRepository<MembershipPlan,UUID> {
    List<MembershipPlan> findByActiveTrueOrderByPriceAsc();
}
