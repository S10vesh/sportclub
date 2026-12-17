package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;
@Entity @Table(name="membership_plans")
public class MembershipPlan {
    @Id public UUID id;
    @Column(nullable=false,unique=true,length=30) public String code;
    @Column(nullable=false,length=120) public String name;
    @Column(nullable=false,length=500) public String description;
    @Column(name="membership_type",nullable=false,length=30) public String membershipType;
    @Column(nullable=false,precision=12,scale=2) public BigDecimal price;
    @Column(name="duration_days",nullable=false) public int durationDays;
    @Column(name="visit_limit") public Integer visitLimit;
    @Column(nullable=false) public boolean active=true;
}
