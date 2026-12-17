package ru.mirea.fitness.filter;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.error.ApiException;
import java.util.*;
public final class BookingFilter {
    private BookingFilter() {}
    /** Escape LIKE metacharacters so user input remains a literal search term. */
    public static String like(String input) {
        return "%" + input.toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_") + "%";
    }
    public static Specification<Booking> of(BookingQuery f) {
        if(f.minDuration()!=null && f.maxDuration()!=null && f.minDuration()>f.maxDuration())
            throw ApiException.bad("Минимум длительности больше максимума");
        if(f.durationOp()!=null && f.duration()==null) throw ApiException.bad("Укажите длительность для сравнения");
        return (r,q,b)-> {
            List<Predicate> p=new ArrayList<>();
            if(f.q()!=null && !f.q().isBlank()) {
                String term=like(f.q().trim());
                p.add(b.or(b.like(b.lower(r.get("trainingName")),term,'\\'), b.like(b.lower(r.get("trainerName")),term,'\\'),
                        b.like(b.lower(r.get("code")),term,'\\'),b.like(b.lower(r.get("member").get("fullName")),term,'\\'),
                        b.like(b.lower(r.get("category")),term,'\\')));
            }
            if(f.memberId()!=null) p.add(b.equal(r.get("member").get("uuid"),f.memberId()));
            if(f.status()!=null) p.add(b.equal(r.get("status"),f.status()));
            if(f.personal()!=null) p.add(b.equal(r.get("personal"),f.personal()));
            // Default view is active records; archived=true means archive only.
            p.add(b.equal(r.get("archived"),Boolean.TRUE.equals(f.archived())));
            if(f.tag()!=null && !f.tag().isBlank()) { q.distinct(true); p.add(b.equal(r.join("tags"),f.tag().trim())); }
            Path<Integer> d=r.get("durationMinutes");
            if(f.loadLevel()!=null) p.add(switch(f.loadLevel()) {
                case NORMAL -> b.le(d,60); case INTENSE -> b.between(d,61,90); case HIGH -> b.gt(d,90);
            });
            if(f.minDuration()!=null) p.add(b.ge(d,f.minDuration()));
            if(f.maxDuration()!=null) p.add(b.le(d,f.maxDuration()));
            if(f.duration()!=null) p.add(switch(f.durationOp()==null?BookingQuery.Comparison.EQ:f.durationOp()) {
                case EQ -> b.equal(d,f.duration()); case NE -> b.notEqual(d,f.duration()); case LT -> b.lt(d,f.duration());
                case LTE -> b.le(d,f.duration()); case GT -> b.gt(d,f.duration()); case GTE -> b.ge(d,f.duration());
            });
            return b.and(p.toArray(Predicate[]::new));
        };
    }
}
