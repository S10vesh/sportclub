package ru.mirea.fitness.service.payment;
import ru.mirea.fitness.domain.MembershipOrder;
public interface PaymentGateway {
    record Payment(String id,String status,boolean paid,String checkoutUrl) {}
    boolean configured();
    Payment create(MembershipOrder order);
    Payment fetch(MembershipOrder order);
}
