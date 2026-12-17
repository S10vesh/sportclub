package ru.mirea.fitness.dto;
import jakarta.validation.constraints.*;
import ru.mirea.fitness.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
public final class ClientApi {
    private ClientApi() {}
    public record Register(@NotBlank @Size(max=120) String fullName,
            @NotBlank @Pattern(regexp="[+0-9() \\-]{7,30}") String phone,
            @NotBlank @Email @Size(max=120) String email,@NotBlank @Size(max=72) String password, @NotNull UUID verificationTicket, @NotBlank @Pattern(regexp="[0-9]{6}") String verificationCode) {
        @Override public String toString() { return "Register[credentials redacted]"; }
    }
    public record SendCode(@NotBlank @Email @Size(max=120) String email) {}
    public record CodeSent(UUID ticket, int expiresInSeconds, int resendAfterSeconds) {}
    public record PlanView(UUID id,String code,String name,String description,String membershipType,BigDecimal price,
            String currency,int durationDays,Integer visitLimit) {}
    public record Catalog(List<PlanView> plans,boolean paymentsConfigured,String paymentMode,String qrKind) {}
    public record Purchase(@NotNull UUID planId,@NotNull UUID requestKey) {}
    public record OrderView(UUID id,String planName,String memberName,BigDecimal amount,String currency,
            PaymentStatus status,String provider,String providerPaymentId,String checkoutUrl,
            boolean test,Instant createdAt,Instant paidAt,long version) {}
    public record MembershipView(UUID id,UUID orderId,String planName,String membershipType,Integer visitLimit,
            Instant startsAt,Instant expiresAt,String status,boolean test) {}
    public static PlanView plan(MembershipPlan p) { return new PlanView(p.id,p.code,p.name,p.description,p.membershipType,p.price,"RUB",p.durationDays,p.visitLimit); }
    public static OrderView order(MembershipOrder o) { return new OrderView(o.id,o.planName,o.member.fullName,o.amount,o.currency,
            o.status,o.provider,o.providerPaymentId,o.checkoutUrl,true,o.createdAt,o.paidAt,o.version); }
    public static MembershipView membership(ClientMembership m) {
        Instant now=Instant.now();
        return new MembershipView(m.id,m.order.id,m.planName,m.membershipType,m.visitLimit,m.startsAt,m.expiresAt,
            !m.expiresAt.isAfter(now)?"EXPIRED":m.startsAt.isAfter(now)?"SCHEDULED":"ACTIVE",true);
    }
}
