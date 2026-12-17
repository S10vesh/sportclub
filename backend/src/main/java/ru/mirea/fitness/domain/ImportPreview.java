package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="import_previews")
public class ImportPreview {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) @JoinColumn(name="owner_id") public UserAccount owner;
    @Column(nullable=false,length=20) public String mode;
    @Column(name="csv_text",nullable=false,columnDefinition="text") public String csvText;
    @Column(name="expires_at",nullable=false) public Instant expiresAt;
    @Column(nullable=false) public boolean applied;
}
