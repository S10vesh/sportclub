package ru.mirea.fitness.service.payment;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.error.ApiException;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class YooKassaGatewayTest {
    HttpServer server;YooKassaTestGateway gateway;ObjectMapper json=new ObjectMapper();
    MembershipOrder order;ObjectNode response;
    AtomicReference<String> requestBody=new AtomicReference<>(),key=new AtomicReference<>(),authorization=new AtomicReference<>();
    @BeforeEach void setup() throws Exception {
        order=new MembershipOrder();order.id=UUID.randomUUID();order.owner=new UserAccount();order.owner.id=UUID.randomUUID();order.amount=new BigDecimal("1490.00");order.planName="Базовый";
        response=json.createObjectNode();response.put("id",UUID.randomUUID().toString());response.put("status","pending");response.put("paid",false);response.put("test",true);
        response.putObject("amount").put("value","1490.00").put("currency","RUB");
        response.putObject("recipient").put("account_id","123456");
        response.putObject("metadata").put("order_id",order.id.toString()).put("client_id",order.owner.id.toString());
        response.putObject("confirmation").put("confirmation_url","https://yoomoney.ru/payments/external/confirmation?orderId="+order.id);
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/v3/payments",exchange->{
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            key.set(exchange.getRequestHeaders().getFirst("Idempotence-Key"));authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes=json.writeValueAsBytes(response);exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(200,bytes.length);try(var out=exchange.getResponseBody()){out.write(bytes);}
        });server.start();
        gateway=new YooKassaTestGateway(HttpClient.newHttpClient(),json,URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v3/"),"123456","test_secret_123456","http://localhost:8080");
    }
    @AfterEach void stop(){server.stop(0);}
    @Test void createsRealApiContractWithIdempotencyAndServerAmount() throws Exception {
        var result=gateway.create(order);JsonNode body=json.readTree(requestBody.get());
        assertEquals("pending",result.status());assertEquals(order.id.toString(),key.get());assertTrue(authorization.get().startsWith("Basic "));
        assertEquals("1490.00",body.path("amount").path("value").asText());assertTrue(body.path("capture").asBoolean());
        assertEquals("redirect",body.path("confirmation").path("type").asText());
        assertEquals("http://localhost:8080/?order="+order.id,body.path("confirmation").path("return_url").asText());
        assertEquals(order.id.toString(),body.path("metadata").path("order_id").asText());
    }
    @Test void rejectsLivePaymentWrongAmountForeignOrderAndHost(){
        response.put("test",false);assertThrows(ApiException.class,()->gateway.create(order));response.put("test",true);
        ((ObjectNode)response.get("amount")).put("value","0.01");assertThrows(ApiException.class,()->gateway.create(order));((ObjectNode)response.get("amount")).put("value","1490.00");
        ((ObjectNode)response.get("metadata")).put("order_id",UUID.randomUUID().toString());assertThrows(ApiException.class,()->gateway.create(order));((ObjectNode)response.get("metadata")).put("order_id",order.id.toString());
        ((ObjectNode)response.get("confirmation")).put("confirmation_url","https://yoomoney.ru.evil.example/pay");assertThrows(ApiException.class,()->gateway.create(order));
    }
    @Test void rejectsLiveKeyAndUnpaidSucceededStatus(){
        var live=new YooKassaTestGateway(HttpClient.newHttpClient(),json,URI.create("http://127.0.0.1:"+server.getAddress().getPort()+"/v3/"),"123456","live_secret_123456","http://localhost:8080");
        assertFalse(live.configured());assertThrows(ApiException.class,()->live.create(order));assertNull(requestBody.get());
        response.put("status","succeeded");response.put("paid",false);assertThrows(ApiException.class,()->gateway.create(order));
        response.put("paid",true);order.providerPaymentId=response.get("id").asText();assertEquals("succeeded",gateway.fetch(order).status());
    }
}
