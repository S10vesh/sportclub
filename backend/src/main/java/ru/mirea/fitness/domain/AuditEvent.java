package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="audit_events")
public class AuditEvent {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @Column(nullable=false,length=120) public String actor;
    @Column(name="event_type",nullable=false,length=40) public String eventType;
    @Column(name="entity_type",nullable=false,length=40) public String entityType;
    @Column(name="entity_id") public UUID entityId;
    @Column(name="occurred_at",nullable=false) public Instant occurredAt = Instant.now();
    @Column(nullable=false,length=500) public String description;
    @Column(name="correlation_id",nullable=false,length=64) public String correlationId;
}
