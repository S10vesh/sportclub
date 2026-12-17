package ru.mirea.fitness.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.dto.*;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.filter.Paging;
import ru.mirea.fitness.repository.*;
import ru.mirea.fitness.security.CurrentUser;
import ru.mirea.fitness.service.payment.PaymentGateway;
import java.time.*;
import java.util.*;
@Service @Transactional(readOnly=true)
public class ClientOrderService {
    private final UserRepository users;private final MemberRepository members;private final PlanRepository plans;
    private final OrderRepository orders;private final MembershipRepository memberships;private final AuditService audit;
    private final PaymentGateway gateway;
    public ClientOrderService(UserRepository users,MemberRepository members,PlanRepository plans,OrderRepository orders,
            MembershipRepository memberships,AuditService audit,PaymentGateway gateway) {
        this.users=users;this.members=members;this.plans=plans;this.orders=orders;this.memberships=memberships;this.audit=audit;this.gateway=gateway;
    }
    private UserAccount client() {
        UserAccount u=users.findById(CurrentUser.get().id).orElseThrow(ApiException::unauthorized);
        if(!u.roles.contains(Role.CLIENT) || u.member==null || !u.member.active) throw ApiException.forbidden("Личный кабинет клиента отключен или не связан с карточкой клиента");
        return u;
    }
    public Api.MemberView profile() { return Api.member(client().member); }
    public ClientApi.Catalog catalog() {
        client();return new ClientApi.Catalog(plans.findByActiveTrueOrderByPriceAsc().stream().map(ClientApi::plan).toList(),
            gateway.configured(),"YOOKASSA_TEST","CHECKOUT_LINK");
    }
    @Transactional public UUID prepare(ClientApi.Purchase r) {
        UserAccount u=users.lockById(client().id).orElseThrow(ApiException::unauthorized);
        var existing=orders.findByOwnerIdAndRequestKey(u.id,r.requestKey());
        if(existing.isPresent()) {
            if(!existing.get().plan.id.equals(r.planId())) throw ApiException.conflict("Ключ запроса уже использован для другого тарифа");
            return existing.get().id;
        }
        if(!gateway.configured()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Подключите тестовый магазин ЮKassa в настройках сервера");
        if(orders.countByOwnerIdAndCreatedAtAfter(u.id,Instant.now().minusSeconds(300))>=10)
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"Слишком много заказов. Подождите пять минут");
        MembershipPlan p=plans.findById(r.planId()).filter(plan->plan.active).orElseThrow(()->ApiException.missing("Тариф недоступен"));
        MembershipOrder o=new MembershipOrder();o.owner=u;o.member=u.member;o.plan=p;o.requestKey=r.requestKey();
        o.planName=p.name;o.membershipType=p.membershipType;o.durationDays=p.durationDays;o.visitLimit=p.visitLimit;o.amount=p.price;
        orders.saveAndFlush(o);audit.record("ORDER_CREATE","ORDER",o.id,"Тестовая покупка: "+p.name);return o.id;
    }
    private MembershipOrder owned(UUID id,boolean lock) {
        var o=(lock?orders.lockById(id):orders.findById(id)).orElseThrow(()->ApiException.missing("Заказ не найден"));
        if(!o.owner.id.equals(client().id)) throw ApiException.missing("Заказ не найден");
        return o;
    }
    @Transactional public ClientApi.OrderView checkout(UUID id) {
        MembershipOrder o=owned(id,true);
        if(o.status==PaymentStatus.CREATED) accept(o,gateway.create(o));
        orders.flush();return ClientApi.order(o);
    }
    @Transactional public ClientApi.OrderView refresh(UUID id) {
        MembershipOrder o=owned(id,true);
        if(o.status==PaymentStatus.CREATED) throw ApiException.conflict("Сначала создайте платеж");
        if(o.status==PaymentStatus.PENDING) accept(o,gateway.fetch(o));
        orders.flush();return ClientApi.order(o);
    }
    private void accept(MembershipOrder o,PaymentGateway.Payment p) {
        o.providerPaymentId=p.id();if(p.checkoutUrl()!=null) o.checkoutUrl=p.checkoutUrl();
        switch(p.status()) {
            case "succeeded" -> {
                if(!p.paid()) throw ApiException.conflict("Платеж не подтвержден");
                o.status=PaymentStatus.SUCCEEDED;o.paidAt=Instant.now();grant(o);
                audit.record("TEST_PAYMENT_SUCCEEDED","ORDER",o.id,"Тестовая оплата подтверждена сервером ЮKassa");
            }
            case "canceled" -> { o.status=PaymentStatus.CANCELED;audit.record("TEST_PAYMENT_CANCELED","ORDER",o.id,"Платеж отменен"); }
            default -> o.status=PaymentStatus.PENDING;
        }
    }
    private void grant(MembershipOrder o) {
        if(memberships.existsByOrderId(o.id)) return;
        Member member=members.lockById(o.member.id).orElseThrow(()->ApiException.missing("Клиент не найден"));
        Instant now=Instant.now(),start=memberships.latestExpiry(member.id).filter(expiry->expiry.isAfter(now)).orElse(now);
        ClientMembership m=new ClientMembership();m.owner=o.owner;m.member=member;m.order=o;
        m.planName=o.planName;m.membershipType=o.membershipType;m.visitLimit=o.visitLimit;
        m.startsAt=start;m.expiresAt=start.plus(Duration.ofDays(o.durationDays));memberships.save(m);
        // A future renewal must not change the legacy current plan prematurely.
        if(!start.isAfter(now)) member.membershipType=o.membershipType;
    }
    public ClientApi.OrderView get(UUID id) { return ClientApi.order(owned(id,false)); }
    public String qrUrl(UUID id) {
        MembershipOrder o=owned(id,false);
        if(o.status!=PaymentStatus.PENDING || o.checkoutUrl==null) throw ApiException.conflict("QR доступен только для ожидающего оплаты заказа");
        return o.checkoutUrl;
    }
    public Api.PageView<ClientApi.OrderView> orders(int page,int size) {
        return Api.PageView.of(orders.findByOwnerId(client().id,Paging.of(page,size,"createdAt,desc",Set.of("createdAt"))).map(ClientApi::order));
    }
    public List<ClientApi.MembershipView> memberships() { return memberships.findByOwnerIdOrderByStartsAtDesc(client().id).stream().map(ClientApi::membership).toList(); }
    public Api.PageView<ClientApi.OrderView> adminOrders(int page,int size) {
        return Api.PageView.of(orders.findAll(Paging.of(page,size,"createdAt,desc",Set.of("createdAt"))).map(ClientApi::order));
    }
}
