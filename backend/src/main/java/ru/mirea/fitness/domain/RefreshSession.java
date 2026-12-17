package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="refresh_sessions")
public class RefreshSession {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @ManyToOne(fetch=FetchType.EAGER,optional=false) @JoinColumn(name="user_id") public UserAccount user;
    @Column(name="token_hash",nullable=false,unique=true,length=64) public String tokenHash;
    @Column(name="expires_at",nullable=false) public Instant expiresAt;
    @Column(nullable=false) public boolean revoked;
    @Column(name="auth_version",nullable=false) public long authVersion;
}
