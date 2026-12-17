package ru.mirea.fitness;

import com.fasterxml.jackson.databind.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.domain.Role;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.repository.*;
import ru.mirea.fitness.service.payment.PaymentGateway;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:commerce;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc @ActiveProfiles("test") @Import(ClientCommerceTest.GatewayConfig.class)
class ClientCommerceTest {
    @TestConfiguration static class GatewayConfig { @Bean @Primary FakeGateway fakeGateway(){return new FakeGateway();} }
    static class FakeGateway implements PaymentGateway {
        final Map<UUID,Payment> payments=new ConcurrentHashMap<>();
        final AtomicInteger creates=new AtomicInteger();
        boolean ready=true,failNext=false;
        public boolean configured(){return ready;}
        public Payment create(MembershipOrder o){
            creates.incrementAndGet();
            if(failNext){failNext=false;throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Temporary provider failure");}
            return payments.computeIfAbsent(o.id,k->new Payment(UUID.randomUUID().toString(),"pending",false,"https://yoomoney.ru/api-pages/v2/payment-confirm/epl?orderId="+o.id));
        }
        public Payment fetch(MembershipOrder o){return payments.get(o.id);}
        void status(UUID order,String status){Payment p=payments.get(order);payments.put(order,new Payment(p.id(),status,status.equals("succeeded"),p.checkoutUrl()));}
    }
    @org.springframework.test.context.bean.override.mockito.MockitoBean ru.mirea.fitness.service.EmailSender mail;
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired FakeGateway gateway;
    @Autowired PlanRepository plans;@Autowired OrderRepository orders;@Autowired MembershipRepository memberships;
    @Autowired UserRepository users;@Autowired MemberRepository members;@Autowired PasswordEncoder encoder;@Autowired TransactionTemplate tx;
    final UUID planId=UUID.fromString("10000000-0000-4000-8000-000000000001");
    static final AtomicInteger sequence=new AtomicInteger();
    String admin;
    @BeforeEach void setup() throws Exception {
        gateway.ready=true;gateway.failNext=false;gateway.payments.clear();gateway.creates.set(0);
        tx.executeWithoutResult(s->{
            MembershipPlan p=new MembershipPlan();p.id=planId;p.code="BASIC";p.name="Базовый";p.description="8 посещений";
            p.membershipType="BASIC";p.price=new BigDecimal("1490.00");p.durationDays=30;p.visitLimit=8;plans.save(p);
            UserAccount a=users.findByEmail("admin@example.org").orElseThrow();a.mustChangePassword=false;a.passwordHash=encoder.encode("Permanent1!Test");a.failedAttempts=0;a.lockedUntil=null;a.authVersion++;users.save(a);
        });
        admin=login("admin@example.org","Permanent1!Test");
    }
    JsonNode request(String path,Object body,String token,int status) throws Exception {
        var r=post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))
            .with(req->{req.setRemoteAddr("192.0.2."+sequence.incrementAndGet());return req;});
        if(token!=null)r.header("Authorization","Bearer "+token);
        return json.readTree(mvc.perform(r).andExpect(status().is(status)).andReturn().getResponse().getContentAsByteArray());
    }
    String login(String email,String password) throws Exception {
        return request("/api/auth/login",Map.of("email",email,"password",password),null,200).get("accessToken").asText();
    }
    String client() throws Exception {
        String suffix=UUID.randomUUID().toString().substring(0,8),email="client"+suffix+"@example.org";
        java.util.concurrent.atomic.AtomicReference<String> code=new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(i->{code.set(i.getArgument(1));return null;}).when(mail).sendCode(org.mockito.ArgumentMatchers.eq(email),org.mockito.ArgumentMatchers.anyString());
        JsonNode sent=request("/api/auth/register/send-code",Map.of("email",email),null,200);
        JsonNode u=request("/api/auth/register",Map.of("verificationTicket",sent.get("ticket").asText(),"verificationCode",code.get(),"fullName","Клиент "+suffix,"phone","+79"+System.nanoTime()%1000000000,"email",email,"password","ClientPassword1!","roles",List.of("ADMIN")),null,201);
        assertEquals(List.of("CLIENT"),json.convertValue(u.get("roles"),List.class));assertFalse(u.get("mustChangePassword").asBoolean());assertFalse(u.has("passwordHash"));assertNotNull(u.get("memberId"));
        return login(email,"ClientPassword1!");
    }
    JsonNode buy(String token,UUID requestKey) throws Exception {
        return request("/api/client/orders",Map.of("planId",planId,"requestKey",requestKey,"amount","0.01"),token,201);
    }
    @Test void registrationRequiresEmailProofAndDoesNotCreateAccountOnWrongCode() throws Exception {
        String email="proof"+UUID.randomUUID().toString().substring(0,8)+"@example.org";
        var captured=new java.util.concurrent.atomic.AtomicReference<String>();
        org.mockito.Mockito.doAnswer(i->{captured.set(i.getArgument(1));return null;}).when(mail).sendCode(org.mockito.ArgumentMatchers.eq(email),org.mockito.ArgumentMatchers.anyString());
        var body=new java.util.HashMap<String,Object>(Map.of("fullName","Тест Клиент","phone","+79008887766","email",email,"password","ClientPassword1!"));
        request("/api/auth/register",body,null,400);
        JsonNode sent=request("/api/auth/register/send-code",Map.of("email",email),null,200);
        assertFalse(sent.has("code"));
        body.put("verificationTicket",sent.get("ticket").asText());body.put("verificationCode",captured.get().equals("000000")?"111111":"000000");
        request("/api/auth/register",body,null,400);assertTrue(users.findByEmail(email).isEmpty());
        body.put("email","other@example.org");body.put("verificationCode",captured.get());
        request("/api/auth/register",body,null,400);
        body.put("email",email);request("/api/auth/register",body,null,201);
        request("/api/auth/register",body,null,400);
    }
    @Test void registrationIsIsolatedFromStaffAndOtherClients() throws Exception {
        String first=client(),second=client();JsonNode o=buy(first,UUID.randomUUID());String id=o.get("id").asText();
        for(String path:List.of("/api/bookings","/api/members","/api/analytics/summary","/api/admin/users"))
            mvc.perform(get(path).header("Authorization","Bearer "+first)).andExpect(status().isForbidden());
        mvc.perform(get("/api/client/catalog").header("Authorization","Bearer "+admin)).andExpect(status().isForbidden());
        mvc.perform(get("/api/client/orders/"+id).header("Authorization","Bearer "+second)).andExpect(status().isNotFound());
        mvc.perform(get("/api/client/orders/"+id+"/qr").header("Authorization","Bearer "+second)).andExpect(status().isNotFound());
        request("/api/client/orders/"+id+"/refresh",Map.of(),second,404);
        request("/api/client/orders/"+id+"/checkout",Map.of(),second,404);
        mvc.perform(get("/api/client/memberships").header("Authorization","Bearer "+second)).andExpect(jsonPath("$.length()").value(0));
    }
    @Test void pendingPaymentUsesServerPriceAndQrDecodesToProviderUrl() throws Exception {
        String token=client();JsonNode o=buy(token,UUID.randomUUID());assertEquals(0,new BigDecimal("1490.00").compareTo(o.get("amount").decimalValue()));
        assertEquals("PENDING",o.get("status").asText());assertTrue(o.get("test").asBoolean());
        mvc.perform(get("/api/client/memberships").header("Authorization","Bearer "+token)).andExpect(jsonPath("$.length()").value(0));
        byte[] png=mvc.perform(get("/api/client/orders/"+o.get("id").asText()+"/qr").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG)).andReturn().getResponse().getContentAsByteArray();
        var image=ImageIO.read(new ByteArrayInputStream(png));
        var source=new RGBLuminanceSource(image.getWidth(),image.getHeight(),image.getRGB(0,0,image.getWidth(),image.getHeight(),null,0,image.getWidth()));
        String url=new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText();
        assertEquals(o.get("checkoutUrl").asText(),url);
    }
    @Test void idempotentCheckoutAndConcurrentRefreshGrantOnce() throws Exception {
        String token=client();UUID key=UUID.randomUUID();JsonNode o=buy(token,key),same=buy(token,key);
        assertEquals(o.get("id"),same.get("id"));assertEquals(1,gateway.creates.get());
        UUID id=UUID.fromString(o.get("id").asText());gateway.status(id,"succeeded");
        try(ExecutorService pool=Executors.newFixedThreadPool(2)){
            var calls=pool.invokeAll(List.<Callable<JsonNode>>of(
                ()->request("/api/client/orders/"+id+"/refresh",Map.of(),token,200),
                ()->request("/api/client/orders/"+id+"/refresh",Map.of(),token,200)));
            for(var result:calls)assertEquals("SUCCEEDED",result.get().get("status").asText());
        }
        request("/api/client/orders/"+id+"/refresh",Map.of(),token,200);
        assertEquals(1,memberships.findAll().stream().filter(m->m.order.id.equals(id)).count());
        mvc.perform(get("/api/client/memberships").header("Authorization","Bearer "+token)).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].status").value("ACTIVE"));
    }
    @Test void renewalExtendsDatesAndSnapshotsSurvivePlanChange() throws Exception {
        String token=client();JsonNode first=buy(token,UUID.randomUUID());UUID id=UUID.fromString(first.get("id").asText());
        tx.executeWithoutResult(s->{MembershipPlan p=plans.findById(planId).orElseThrow();p.price=new BigDecimal("3000.00");p.durationDays=60;plans.save(p);});
        gateway.status(id,"succeeded");request("/api/client/orders/"+id+"/refresh",Map.of(),token,200);
        JsonNode second=buy(token,UUID.randomUUID());UUID next=UUID.fromString(second.get("id").asText());gateway.status(next,"succeeded");
        request("/api/client/orders/"+next+"/refresh",Map.of(),token,200);
        var ms=memberships.findAll().stream().filter(m->m.order.id.equals(id)||m.order.id.equals(next)).sorted(Comparator.comparing(m->m.startsAt)).toList();
        assertEquals(2,ms.size());assertEquals(Duration.ofDays(30),Duration.between(ms.get(0).startsAt,ms.get(0).expiresAt));
        assertEquals(ms.get(0).expiresAt,ms.get(1).startsAt);assertEquals(Duration.ofDays(60),Duration.between(ms.get(1).startsAt,ms.get(1).expiresAt));
        assertEquals(new BigDecimal("1490.00"),orders.findById(id).orElseThrow().amount);
    }
    @Test void cancellationAndProviderFailureDoNotGrantMembership() throws Exception {
        String token=client();UUID key=UUID.randomUUID();gateway.failNext=true;
        request("/api/client/orders",Map.of("planId",planId,"requestKey",key),token,503);
        JsonNode o=buy(token,key);UUID id=UUID.fromString(o.get("id").asText());gateway.status(id,"canceled");
        assertEquals("CANCELED",request("/api/client/orders/"+id+"/refresh",Map.of(),token,200).get("status").asText());
        assertFalse(memberships.existsByOrderId(id));
        mvc.perform(get("/api/client/orders/"+id+"/qr").header("Authorization","Bearer "+token)).andExpect(status().isConflict());
    }
    @Test void missingKeysWeakPasswordsAndInactiveClientsAreHandled() throws Exception {
        String token=client();gateway.ready=false;
        mvc.perform(get("/api/client/catalog").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("$.paymentsConfigured").value(false));
        request("/api/client/orders",Map.of("planId",planId,"requestKey",UUID.randomUUID()),token,503);
        request("/api/auth/register",Map.of("fullName","Клиент","phone","+79001110000","email","weak@example.org","password","12345678"),null,400);
        JsonNode me=json.readTree(mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        UUID memberId=UUID.fromString(me.get("memberId").asText());
        tx.executeWithoutResult(s->{Member m=members.findByUuid(memberId).orElseThrow();m.active=false;members.save(m);});
        mvc.perform(get("/api/client/catalog").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
    }
}
