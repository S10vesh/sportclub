package ru.mirea.fitness.service.payment;

import com.fasterxml.jackson.databind.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import ru.mirea.fitness.domain.MembershipOrder;
import ru.mirea.fitness.error.ApiException;
import java.io.IOException;
import java.math.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/** Sandbox only. An actual live key or a non-test payment cannot activate a membership. */
@Component
public class YooKassaTestGateway implements PaymentGateway {
    private final HttpClient http;private final ObjectMapper json;private final URI api;
    private final String shopId,secret,publicBase;
    @org.springframework.beans.factory.annotation.Autowired
    public YooKassaTestGateway(ObjectMapper json,@Value("${app.payments.shop-id:}") String shopId,
            @Value("${app.payments.secret-key:}") String secret,@Value("${app.payments.public-base-url:http://localhost:8080}") String publicBase) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).followRedirects(HttpClient.Redirect.NEVER).build(),
            json,URI.create("https://api.yookassa.ru/v3/"),shopId,secret,publicBase);
    }
    // Separate constructor allows local HTTP contract tests; production API host is fixed above.
    YooKassaTestGateway(HttpClient http,ObjectMapper json,URI api,String shopId,String secret,String publicBase) {
        this.http=http;this.json=json;this.api=api;this.shopId=shopId.trim();this.secret=secret.trim();
        URI base=URI.create(publicBase);
        if(!Set.of("http","https").contains(base.getScheme()) || base.getHost()==null || base.getUserInfo()!=null || base.getQuery()!=null || base.getFragment()!=null)
            throw new IllegalArgumentException("PAYMENT_PUBLIC_BASE_URL must be an absolute HTTP(S) URL");
        this.publicBase=publicBase.replaceAll("/+$","");
    }
    @Override public boolean configured() { return shopId.matches("[0-9]{1,30}") && secret.startsWith("test_") && secret.length()>10; }
    private void requireConfigured() {
        if(!configured()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
            "Тестовая оплата пока не подключена. Нужны shopId и секретный ключ test_ тестового магазина ЮKassa");
    }
    @Override public Payment create(MembershipOrder o) {
        requireConfigured();
        String description="Абонемент "+o.planName+" / "+o.id;
        Map<String,Object> body=Map.of("amount",Map.of("value",o.amount.setScale(2,RoundingMode.UNNECESSARY).toPlainString(),"currency","RUB"),
            "capture",true,"payment_method_data",Map.of("type","bank_card"),
            "confirmation",Map.of("type","redirect","return_url",publicBase+"/?order="+o.id),
            "description",description.substring(0,Math.min(128,description.length())),
            "metadata",Map.of("order_id",o.id.toString(),"client_id",o.owner.id.toString()));
        return verify(send("POST","payments",body,o.id.toString()),o);
    }
    @Override public Payment fetch(MembershipOrder o) {
        requireConfigured();
        if(o.providerPaymentId==null) throw ApiException.conflict("Платеж еще не создан");
        UUID.fromString(o.providerPaymentId);
        return verify(send("GET","payments/"+o.providerPaymentId,null,null),o);
    }
    private JsonNode send(String method,String path,Object body,String idempotency) {
        try {
            String auth=Base64.getEncoder().encodeToString((shopId+":"+secret).getBytes(StandardCharsets.UTF_8));
            var builder=HttpRequest.newBuilder(api.resolve(path)).timeout(Duration.ofSeconds(15))
                .header("Authorization","Basic "+auth).header("Accept","application/json");
            if(idempotency!=null) builder.header("Idempotence-Key",idempotency);
            builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():
                HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body),StandardCharsets.UTF_8));
            if(body!=null) builder.header("Content-Type","application/json");
            var response=http.send(builder.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if(response.statusCode()<200 || response.statusCode()>=300)
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"ЮKassa отклонила запрос (HTTP "+response.statusCode()+"). Проверьте настройки тестового магазина и повторите");
            return json.readTree(response.body());
        } catch(InterruptedException e) { Thread.currentThread().interrupt();throw unavailable(); }
          catch(IOException e) { throw unavailable(); }
    }
    private ApiException unavailable() { return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Нет ответа от тестовой ЮKassa. Заказ сохранен — попробуйте еще раз"); }
    private Payment verify(JsonNode p,MembershipOrder o) {
        try {
            String id=p.path("id").asText();UUID.fromString(id);
            if(!p.path("test").isBoolean() || !p.path("test").booleanValue() ||
               !p.path("amount").path("currency").asText().equals("RUB") ||
               new BigDecimal(p.path("amount").path("value").asText()).compareTo(o.amount)!=0 ||
               !p.path("recipient").path("account_id").asText().equals(shopId) ||
               !p.path("metadata").path("order_id").asText().equals(o.id.toString()) ||
               !p.path("metadata").path("client_id").asText().equals(o.owner.id.toString()) ||
               (o.providerPaymentId!=null && !o.providerPaymentId.equals(id))) throw rejected();
            String status=p.path("status").asText();
            if(!Set.of("pending","waiting_for_capture","succeeded","canceled").contains(status)) throw rejected();
            boolean paid=p.path("paid").asBoolean(false);
            if(status.equals("succeeded") && !paid) throw rejected();
            String url=p.path("confirmation").path("confirmation_url").asText(null);
            if(url!=null) {
                URI uri=URI.create(url);String host=uri.getHost();
                if(!"https".equals(uri.getScheme()) || host==null || uri.getUserInfo()!=null || url.length()>2048 ||
                   !(host.equals("yoomoney.ru") || host.endsWith(".yoomoney.ru") || host.equals("yookassa.ru") || host.endsWith(".yookassa.ru"))) throw rejected();
            }
            if(status.equals("pending") && url==null && o.checkoutUrl==null) throw rejected();
            return new Payment(id,status,paid,url);
        } catch(IllegalArgumentException e) { throw rejected(); }
    }
    private ApiException rejected() { return new ApiException(HttpStatus.BAD_GATEWAY,"Ответ платежного сервиса не прошел проверку. Абонемент не активирован"); }
}
