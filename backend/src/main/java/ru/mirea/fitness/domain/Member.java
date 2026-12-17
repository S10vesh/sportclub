package ru.mirea.fitness.domain;
import jakarta.persistence.*;
import java.util.UUID;
@Entity @Table(name="members")
public class Member {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    @Column(nullable=false,unique=true) public UUID uuid = UUID.randomUUID();
    @Column(name="full_name",nullable=false,length=120) public String fullName;
    @Column(nullable=false,unique=true,length=30) public String phone;
    @Column(nullable=false,unique=true,length=120) public String email;
    @Column(name="membership_type",nullable=false,length=30) public String membershipType;
    @Column(nullable=false) public boolean active = true;
    @Version public long version;
}
