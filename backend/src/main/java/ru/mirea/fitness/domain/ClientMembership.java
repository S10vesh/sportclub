package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="client_memberships")
public class ClientMembership {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @ManyToOne(optional=false) @JoinColumn(name="owner_id") public UserAccount owner;
    @ManyToOne(optional=false) @JoinColumn(name="member_id") public Member member;
    @OneToOne(optional=false) @JoinColumn(name="order_id",unique=true) public MembershipOrder order;
    @Column(name="plan_name",nullable=false,length=120) public String planName;
    @Column(name="membership_type",nullable=false,length=30) public String membershipType;
    @Column(name="visit_limit") public Integer visitLimit;
    @Column(name="starts_at",nullable=false) public Instant startsAt;
    @Column(name="expires_at",nullable=false) public Instant expiresAt;
}
