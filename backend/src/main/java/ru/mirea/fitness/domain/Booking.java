package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.time.*;
import java.util.*;
@Entity @Table(name="training_registrations")
public class Booking {
    @Id @GeneratedValue(strategy=GenerationType.UUID) @Column(name="uuid") public UUID id;
    @Column(nullable=false,unique=true,length=64) public String code;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) @JoinColumn(name="member_id") public Member member;
    @Column(name="training_name",nullable=false,length=120) public String trainingName;
    @Column(name="trainer_name",nullable=false,length=120) public String trainerName;
    @Column(name="training_date",nullable=false) public LocalDate trainingDate;
    @Column(name="start_time",nullable=false) public LocalTime startTime;
    @Column(name="duration_minutes",nullable=false) public int durationMinutes;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) public BookingStatus status;
    @Column(nullable=false,length=40) public String category;
    @Column(nullable=false) public boolean personal;
    @Column(nullable=false) public boolean archived;
    @ElementCollection @CollectionTable(name="booking_tags",joinColumns=@JoinColumn(name="booking_id",referencedColumnName="uuid"))
    @Column(name="tag",length=40) public Set<String> tags = new LinkedHashSet<>();
    @Column(name="created_at",nullable=false) public LocalDateTime createdAt;
    @Column(name="updated_at",nullable=false) public LocalDateTime updatedAt;
    @Version public long version;
    @PrePersist void create() { createdAt = LocalDateTime.now(Clock.systemUTC()); updatedAt = createdAt; }
    @PreUpdate void update() { updatedAt = LocalDateTime.now(Clock.systemUTC()); }
    public LoadLevel loadLevel() { return LoadLevel.of(durationMinutes); }
}
