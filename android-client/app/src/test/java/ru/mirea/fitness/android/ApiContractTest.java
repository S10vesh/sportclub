package ru.mirea.fitness.android;
import org.junit.*;
import static org.junit.Assert.*;
import okhttp3.mockwebserver.*;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import com.google.gson.*;
import java.util.*;
import ru.mirea.fitness.android.net.FitnessApi;
import ru.mirea.fitness.android.model.ApiModels.*;

/** HTTP contract tests against a local server; no real passwords, JWT or external provider. */
public class ApiContractTest {
    private MockWebServer server;private FitnessApi api;
    @Before public void start() throws Exception {server=new MockWebServer();server.start();api=new Retrofit.Builder().baseUrl(server.url("/api/")).addConverterFactory(GsonConverterFactory.create()).build().create(FitnessApi.class);}
    @After public void stop() throws Exception {server.shutdown();}
    @Test public void nativeLoginAndUserNamesMatchBackend() throws Exception {
        server.enqueue(new MockResponse().setBody("{\"user\":{\"name\":\"Тест\",\"mustChangePassword\":true,\"roles\":[\"EDITOR\"]},\"expiresIn\":900}"));
        var result=api.login(new LoginRequest("synthetic@example.org","synthetic-input")).execute().body();
        var r=server.takeRequest();assertEquals("/api/auth/login",r.getPath());assertEquals("NATIVE",JsonParser.parseString(r.getBody().readUtf8()).getAsJsonObject().get("clientType").getAsString());assertTrue(result.user.canEdit());assertTrue(result.user.mustChangePassword);assertEquals("Тест",result.user.name);
    }
    @Test public void archiveSendsVersionAndRestoreSendsJson() throws Exception {
        server.enqueue(new MockResponse().setBody("{}"));api.archive("record",7).execute();assertEquals("DELETE /api/bookings/record?version=7 HTTP/1.1",server.takeRequest().getRequestLine());
        server.enqueue(new MockResponse().setBody("{}"));api.restore("record",Map.of("version",8)).execute();var r=server.takeRequest();assertEquals("/api/bookings/record/restore",r.getPath());assertEquals(8,JsonParser.parseString(r.getBody().readUtf8()).getAsJsonObject().get("version").getAsInt());
    }
    @Test public void importApplyUsesPreviewIdRatherThanReupload() throws Exception {
        server.enqueue(new MockResponse().setBody("{\"created\":2}"));assertEquals(2,api.applyImport(Map.of("previewId","preview-test")).execute().body().created);var r=server.takeRequest();assertEquals("/api/bookings/import/apply",r.getPath());assertTrue(r.getHeader("Content-Type").startsWith("application/json"));assertEquals("preview-test",JsonParser.parseString(r.getBody().readUtf8()).getAsJsonObject().get("previewId").getAsString());
    }
    @Test public void serverPageAndRoleIsolationDeserializeCorrectly(){Gson g=new Gson();Page<?> page=g.fromJson("{\"number\":2,\"totalPages\":5,\"content\":[]}",Page.class);assertEquals(2,page.number);CurrentUser c=g.fromJson("{\"roles\":[\"CLIENT\"]}",CurrentUser.class);assertTrue(c.isClient());assertFalse(c.canEdit());assertFalse(c.isAdmin());}
}
