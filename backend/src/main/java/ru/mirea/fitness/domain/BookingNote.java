package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="booking_notes")
public class BookingNote {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) @JoinColumn(name="booking_id",referencedColumnName="uuid") public Booking booking;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) @JoinColumn(name="author_id") public UserAccount author;
    @Column(nullable=false,length=2000) public String text;
    @Column(nullable=false) public boolean pinned;
    @Column(name="created_at",nullable=false) public Instant createdAt;
    @Column(name="updated_at",nullable=false) public Instant updatedAt;
    @Version public long version;
    @PrePersist void create() { createdAt = Instant.now(); updatedAt = createdAt; }
    @PreUpdate void update() { updatedAt = Instant.now(); }
}
