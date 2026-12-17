package ru.mirea.fitness.config;
import org.springframework.boot.*;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.repository.*;
import java.time.*;
import java.util.*;
/** Optional demonstration data, only in an entirely empty KR1 domain. */
@Component @Profile("demo") @Order(100)
public class DemoData implements ApplicationRunner {
    private final MemberRepository members;private final BookingRepository bookings;
    public DemoData(MemberRepository members,BookingRepository bookings) { this.members=members;this.bookings=bookings; }
    @Override @Transactional public void run(ApplicationArguments args) {
        if(members.count()!=0 || bookings.count()!=0) return;
        String[] names={"Анна Иванова","Иван Петров","Ольга Сидорова","Дмитрий Волков","Елена Кузнецова"};
        String[] training={"Йога","Силовая тренировка","Плавание","Кардио","Функциональная тренировка"};
        String[] coaches={"Мария Соколова","Алексей Смирнов","Николай Орлов","Ирина Морозова","Алексей Смирнов"};
        String[] categories={"YOGA","STRENGTH","SWIMMING","CARDIO","FUNCTIONAL"};
        int[] durations={60,90,45,30,120};
        List<Member> list=new ArrayList<>();
        for(int i=0;i<5;i++) {
            Member m=new Member();m.fullName=names[i];m.phone="+7900111220"+i;m.email="member"+i+"@example.org";
            m.membershipType=i%2==0?"BASIC":"PREMIUM";list.add(members.save(m));
        }
        LocalDate today=LocalDate.now(ZoneId.of("Europe/Moscow"));
        for(int i=0;i<10;i++) {
            int j=i%5;Booking b=new Booking();b.member=list.get(j);b.code="DEMO-"+String.format("%03d",i+1);
            b.trainingName=training[j];b.trainerName=coaches[j];b.category=categories[j];b.durationMinutes=durations[j];
            b.trainingDate=today.plusDays(i<5?i+1:4-i);b.startTime=LocalTime.of(10+j*2,0);
            b.status=i<5?(i%2==0?BookingStatus.PLANNED:BookingStatus.CONFIRMED):(i%2==0?BookingStatus.COMPLETED:BookingStatus.CANCELLED);
            b.personal=i%3==0;b.archived=i==9;b.tags.add(i%2==0?"утро":"группа");bookings.save(b);
        }
    }
}
