package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="membership_orders")
public class MembershipOrder {
    @Id @GeneratedValue(strategy=GenerationType.UUID) public UUID id;
    @ManyToOne(optional=false) @JoinColumn(name="owner_id") public UserAccount owner;
    @ManyToOne(optional=false) @JoinColumn(name="member_id") public Member member;
    @ManyToOne(optional=false) @JoinColumn(name="plan_id") public MembershipPlan plan;
    @Column(name="request_key",nullable=false) public UUID requestKey;
    @Column(name="plan_name",nullable=false,length=120) public String planName;
    @Column(name="membership_type",nullable=false,length=30) public String membershipType;
    @Column(name="duration_days",nullable=false) public int durationDays;
    @Column(name="visit_limit") public Integer visitLimit;
    @Column(nullable=false,precision=12,scale=2) public BigDecimal amount;
    @Column(nullable=false,length=3) public String currency="RUB";
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) public PaymentStatus status=PaymentStatus.CREATED;
    @Column(nullable=false,length=30) public String provider="YOOKASSA_TEST";
    @Column(name="provider_payment_id",unique=true,length=64) public String providerPaymentId;
    @Column(name="checkout_url",length=2048) public String checkoutUrl;
    @Column(name="created_at",nullable=false) public Instant createdAt=Instant.now();
    @Column(name="paid_at") public Instant paidAt;
    @Version public long version;
}
