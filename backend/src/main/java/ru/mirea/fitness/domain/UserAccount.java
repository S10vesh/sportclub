package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.*;
@Entity @Table(name="user_accounts")
public class UserAccount {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @Column(nullable=false,unique=true,length=120) public String email;
    @Column(nullable=false,length=120) public String name;
    @Column(name="password_hash",nullable=false,length=100) public String passwordHash;
    @Column(nullable=false) public boolean active = true;
    @Column(name="must_change_password",nullable=false) public boolean mustChangePassword = true;
    @Column(name="failed_attempts",nullable=false) public int failedAttempts;
    @Column(name="locked_until") public Instant lockedUntil;
    @Column(name="auth_version",nullable=false) public long authVersion;
    @Version public long version;
    @ManyToOne @JoinColumn(name="member_id",unique=true) public Member member;
    @ElementCollection(fetch=FetchType.EAGER)
    @CollectionTable(name="user_roles",joinColumns=@JoinColumn(name="user_id"))
    @Enumerated(EnumType.STRING) @Column(name="role",length=20)
    public Set<Role> roles = new HashSet<>();
}
