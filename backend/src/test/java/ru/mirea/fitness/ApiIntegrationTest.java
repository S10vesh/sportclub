package ru.mirea.fitness;

import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.repository.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
class ApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired RefreshRepository sessions;
    @Autowired ImportRepository previews;
    @Autowired PasswordEncoder encoder;
    @Autowired TransactionTemplate tx;
    private static final AtomicInteger ip=new AtomicInteger();
    private String admin;
    private final String password="Permanent1!Test";
    @BeforeEach void prepare() throws Exception {
        tx.executeWithoutResult(status->{
            UserAccount a=users.findByEmail("admin@example.org").orElseThrow();
            a.passwordHash=encoder.encode(password);a.active=true;a.mustChangePassword=false;a.failedAttempts=0;a.lockedUntil=null;
            a.authVersion++;a.roles.clear();a.roles.add(Role.ADMIN);sessions.revokeAll(a.id);users.save(a);
        });
        admin=login("admin@example.org",password).get("accessToken").asText();
    }
    JsonNode read(MvcResult r) throws Exception { return json.readTree(r.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)); }
    JsonNode login(String email,String pass) throws Exception {
        return read(mvc.perform(post("/api/auth/login").with(r->{r.setRemoteAddr("10.0.0."+ip.incrementAndGet());return r;})
            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("email",email,"password",pass)))).andExpect(status().isOk()).andReturn());
    }
    JsonNode postJson(String path,Object body,String token,int expected) throws Exception {
        return read(mvc.perform(post(path).header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
            .andExpect(status().is(expected)).andReturn());
    }
    JsonNode member() throws Exception {
        String key=UUID.randomUUID().toString().substring(0,8);
        return postJson("/api/members",Map.of("fullName","Тестовый Клиент "+key,"phone","+7900"+System.nanoTime()%10000000,"email",key+"@example.org","membershipType","BASIC","active",true),admin,201);
    }
    Map<String,Object> bookingBody(String memberId,String code,int duration) {
        Map<String,Object> body=new HashMap<>();
        body.put("code",code);body.put("memberId",memberId);body.put("trainingName","Йога тест");body.put("trainerName","Мария Соколова");
        body.put("trainingDate",LocalDate.now().plusDays(2).toString());body.put("startTime","10:30");
        body.put("durationMinutes",duration);body.put("status","PLANNED");body.put("category","YOGA");body.put("personal",true);body.put("tags",List.of("утро","тест"));
        return body;
    }
    JsonNode booking() throws Exception {
        return postJson("/api/bookings",bookingBody(member().get("id").asText(),"TEST-"+UUID.randomUUID(),90),admin,201);
    }
    String createRole(String role) throws Exception {
        String email=UUID.randomUUID()+"@example.org";
        postJson("/api/admin/users",Map.of("name","Test "+role,"email",email,"roles",List.of(role),"temporaryPassword","Temporary1!Test"),admin,201);
        String token=login(email,"Temporary1!Test").get("accessToken").asText();
        postJson("/api/auth/password",Map.of("currentPassword","Temporary1!Test","newPassword",password),token,200);
        return login(email,password).get("accessToken").asText();
    }
    @Test void contextHealthAndOpenApi() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andExpect(jsonPath("$.paths['/api/bookings/import/preview']").exists());
        mvc.perform(get("/")).andExpect(status().isOk());
    }
    @Test void authenticationAndInputErrorsUseOneFormat() throws Exception {
        mvc.perform(get("/api/bookings").header("X-Correlation-ID","test-correlation")).andExpect(status().isUnauthorized())
            .andExpect(header().string("X-Correlation-ID","test-correlation")).andExpect(jsonPath("$.correlationId").value("test-correlation"))
            .andExpect(jsonPath("$.status").value(401)).andExpect(jsonPath("$.trace").doesNotExist());
        mvc.perform(get("/api/bookings/not-a-uuid").header("Authorization","Bearer "+admin)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/bookings/"+UUID.randomUUID()).header("Authorization","Bearer "+admin)).andExpect(status().isNotFound());
        mvc.perform(get("/api/bookings?size=101").header("Authorization","Bearer "+admin)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/bookings?sort=unknown,asc").header("Authorization","Bearer "+admin)).andExpect(status().isBadRequest());
        postJson("/api/bookings",Map.of("trainingName",""),admin,400);
    }
    @Test void crudOptimisticVersionArchiveAndPermanentDelete() throws Exception {
        JsonNode b=booking();String id=b.get("id").asText();
        Map<String,Object> body=bookingBody(b.get("memberId").asText(),b.get("code").asText(),120);body.put("version",b.get("version").asLong());
        JsonNode changed=read(mvc.perform(put("/api/bookings/"+id).header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.loadLevel").value("HIGH")).andReturn());
        mvc.perform(put("/api/bookings/"+id).header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isConflict());
        JsonNode archived=read(mvc.perform(delete("/api/bookings/"+id+"?version="+changed.get("version")).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.archived").value(true)).andReturn());
        JsonNode restored=postJson("/api/bookings/"+id+"/restore",Map.of("version",archived.get("version").asLong()),admin,200);
        JsonNode a=read(mvc.perform(delete("/api/bookings/"+id+"?version="+restored.get("version")).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andReturn());
        mvc.perform(delete("/api/bookings/"+id+"/permanent?version="+a.get("version")).header("Authorization","Bearer "+admin)).andExpect(status().isNoContent());
        mvc.perform(get("/api/bookings/"+id).header("Authorization","Bearer "+admin)).andExpect(status().isNotFound());
    }
    @Test void searchAllFiltersPaginationAndLiteralWildcards() throws Exception {
        JsonNode b=booking();String memberId=b.get("memberId").asText();
        String query="/api/bookings?memberId="+memberId+"&status=PLANNED&personal=true&loadLevel=INTENSE&durationOp=GTE&duration=90&q="+b.get("code").asText()+"&sort=durationMinutes,desc&page=0&size=1";
        mvc.perform(get(query).param("tag","утро").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(b.get("id").asText()));
        mvc.perform(get("/api/bookings").param("q","%' OR 1=1 --").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/bookings").param("q","%").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/bookings?durationOp=GT").header("Authorization","Bearer "+admin)).andExpect(status().isBadRequest());
    }
    @Test void roleBoundariesAndForcedPasswordChange() throws Exception {
        String email=UUID.randomUUID()+"@example.org";
        postJson("/api/admin/users",Map.of("name","Viewer","email",email,"roles",List.of("VIEWER"),"temporaryPassword","Temporary1!Test"),admin,201);
        JsonNode t=login(email,"Temporary1!Test");String token=t.get("accessToken").asText();
        assertTrue(t.get("user").get("mustChangePassword").asBoolean());assertFalse(t.get("user").has("passwordHash"));
        mvc.perform(get("/api/bookings").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
        postJson("/api/auth/password",Map.of("currentPassword","Temporary1!Test","newPassword",password),token,200);
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+token)).andExpect(status().isUnauthorized());
        String viewer=login(email,password).get("accessToken").asText();
        mvc.perform(get("/api/bookings").header("Authorization","Bearer "+viewer)).andExpect(status().isOk());
        postJson("/api/bookings",bookingBody(member().get("id").asText(),"DENIED-"+UUID.randomUUID(),60),viewer,403);
        mvc.perform(get("/api/admin/users").header("Authorization","Bearer "+viewer)).andExpect(status().isForbidden());
        String editor=createRole("EDITOR");
        postJson("/api/bookings",bookingBody(member().get("id").asText(),"EDITOR-"+UUID.randomUUID(),60),editor,201);
        postJson("/api/members",Map.of("fullName","Новый Клиент","phone","+79001112233","email","no@example.org","membershipType","BASIC","active",true),editor,403);
    }
    @Test void refreshRotatesAndLogoutRevokesSession() throws Exception {
        JsonNode t=login("admin@example.org",password);
        JsonNode next=postJson("/api/auth/refresh",Map.of("refreshToken",t.get("refreshToken").asText()),admin,200);
        postJson("/api/auth/refresh",Map.of("refreshToken",t.get("refreshToken").asText()),admin,401);
        postJson("/api/auth/logout",Map.of("refreshToken",next.get("refreshToken").asText()),admin,200);
        postJson("/api/auth/refresh",Map.of("refreshToken",next.get("refreshToken").asText()),admin,401);
    }
    @Test void notesKeepAuthorAndHaveVersionAndPinnedFlag() throws Exception {
        JsonNode b=booking();String base="/api/bookings/"+b.get("id").asText()+"/notes";
        JsonNode n=postJson(base,Map.of("text","Первая заметка","pinned",true),admin,201);
        mvc.perform(get(base).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$[0].pinned").value(true)).andExpect(jsonPath("$[0].authorName").isNotEmpty());
        String editor=createRole("EDITOR");
        mvc.perform(put(base+"/"+n.get("id").asText()).header("Authorization","Bearer "+editor).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("text","Чужая","pinned",false,"version",0)))).andExpect(status().isForbidden());
        JsonNode updated=read(mvc.perform(put(base+"/"+n.get("id").asText()).header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("text","Изменено","pinned",false,"version",0)))).andExpect(status().isOk()).andReturn());
        mvc.perform(delete(base+"/"+n.get("id").asText()+"?version="+updated.get("version")).header("Authorization","Bearer "+admin)).andExpect(status().isNoContent());
    }
    @Test void bulkReportsPartialResultsAndAdvancesTagVersion() throws Exception {
        JsonNode b=booking();
        JsonNode result=postJson("/api/bookings/bulk",Map.of("ids",List.of(b.get("id").asText(),UUID.randomUUID().toString()),"action","ADD_TAG","tag","новый"),admin,200);
        assertEquals(1,result.get("succeeded").size());assertEquals(1,result.get("errors").size());
        mvc.perform(get("/api/bookings/"+b.get("id").asText()).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(b.get("version").asInt()+1));
    }
    @Test void csvPreviewApplyModesExportAndSingleUse() throws Exception {
        String memberId=member().get("id").asText(),code="CSV-"+UUID.randomUUID();
        String csv=String.join(",",ru.mirea.fitness.service.CsvService.HEADERS)+"\n"+code+","+memberId+",Йога CSV,Тренер,2030-01-01,10:00,60,PLANNED,YOGA,true,утро|тест\n";
        JsonNode preview=read(mvc.perform(multipart("/api/bookings/import/preview").file(new MockMultipartFile("file","input.csv","text/csv",csv.getBytes(java.nio.charset.StandardCharsets.UTF_8))).param("mode","NEW_ONLY").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.validRows").value(1)).andReturn());
        JsonNode applied=postJson("/api/bookings/import/apply",Map.of("previewId",preview.get("previewId").asText()),admin,200);assertEquals(1,applied.get("created").asInt());
        postJson("/api/bookings/import/apply",Map.of("previewId",preview.get("previewId").asText()),admin,409);
        mvc.perform(multipart("/api/bookings/import/preview").file(new MockMultipartFile("file",csv.getBytes(java.nio.charset.StandardCharsets.UTF_8))).param("mode","NEW_ONLY").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.errorRows").value(1));
        JsonNode upsert=read(mvc.perform(multipart("/api/bookings/import/preview").file(new MockMultipartFile("file",csv.replace(",60,",",90,").getBytes(java.nio.charset.StandardCharsets.UTF_8))).param("mode","UPSERT").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andReturn());
        JsonNode update=postJson("/api/bookings/import/apply",Map.of("previewId",upsert.get("previewId").asText()),admin,200);assertEquals(1,update.get("updated").asInt());
        String exported=mvc.perform(get("/api/bookings/export").param("q",code).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(exported.contains(code));assertEquals(2,exported.lines().count());
    }
    @Test void adminDisableResetAndAuditSearch() throws Exception {
        String email=UUID.randomUUID()+"@example.org";
        JsonNode u=postJson("/api/admin/users",Map.of("name","Target","email",email,"roles",List.of("VIEWER"),"temporaryPassword","Temporary1!Test"),admin,201);
        String path="/api/admin/users/"+u.get("id").asText();
        mvc.perform(put(path).header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("name","Target","email",email,"roles",List.of("VIEWER"),"active",false,"version",u.get("version").asLong())))).andExpect(status().isOk());
        postJson("/api/auth/login",Map.of("email",email,"password","Temporary1!Test"),admin,401);
        JsonNode reset=postJson(path+"/reset-password",Map.of("temporaryPassword","ResetPass12!Test"),admin,200);
        assertTrue(reset.get("mustChangePassword").asBoolean());assertFalse(reset.has("temporaryPassword"));
        mvc.perform(get("/api/admin/audit").param("q",email).param("sort","occurredAt,desc").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].correlationId").isNotEmpty());
    }
    @Test void repeatedBadPasswordsLockAccountPersistently() throws Exception {
        String email=UUID.randomUUID()+"@example.org";
        postJson("/api/admin/users",Map.of("name","Lock target","email",email,"roles",List.of("VIEWER"),"temporaryPassword","Temporary1!Test"),admin,201);
        for(int i=0;i<5;i++)postJson("/api/auth/login",Map.of("email",email,"password","wrong"),admin,401);
        postJson("/api/auth/login",Map.of("email",email,"password","Temporary1!Test"),admin,401);
        assertTrue(users.findByEmail(email).orElseThrow().lockedUntil.isAfter(Instant.now()));
    }
    @Test void resetInvalidatesBothPreviouslyIssuedTokens() throws Exception {
        String email=UUID.randomUUID()+"@example.org";
        JsonNode u=postJson("/api/admin/users",Map.of("name","Reset Target","email",email,"roles",List.of("VIEWER"),"temporaryPassword","Temporary1!Test"),admin,201);
        JsonNode t=login(email,"Temporary1!Test");
        postJson("/api/admin/users/"+u.get("id").asText()+"/reset-password",Map.of("temporaryPassword","AnotherTemporary1!Test"),admin,200);
        mvc.perform(get("/api/auth/me").header("Authorization","Bearer "+t.get("accessToken").asText())).andExpect(status().isUnauthorized());
        postJson("/api/auth/refresh",Map.of("refreshToken",t.get("refreshToken").asText()),admin,401);
        assertTrue(login(email,"AnotherTemporary1!Test").get("user").get("mustChangePassword").asBoolean());
    }
    @Test void disabledReferenceAndBusinessRulesAreEnforced() throws Exception {
        JsonNode m=member();String id=m.get("id").asText();
        mvc.perform(put("/api/members/"+id).header("Authorization","Bearer "+admin).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("fullName",m.get("fullName").asText(),"phone",m.get("phone").asText(),"email",m.get("email").asText(),"membershipType","BASIC","active",false,"version",m.get("version").asLong())))).andExpect(status().isOk());
        postJson("/api/bookings",bookingBody(id,"DISABLED-"+UUID.randomUUID(),60),admin,400);
        var futureCompleted=bookingBody(member().get("id").asText(),"FUTURE-"+UUID.randomUUID(),60);futureCompleted.put("status","COMPLETED");
        postJson("/api/bookings",futureCompleted,admin,400);
        var pastPlanned=bookingBody(member().get("id").asText(),"PAST-"+UUID.randomUUID(),60);pastPlanned.put("trainingDate",LocalDate.now().minusDays(2).toString());
        postJson("/api/bookings",pastPlanned,admin,400);
    }
    @Test void csvErrorsOwnerAndExpiryCannotBeBypassed() throws Exception {
        String memberId=member().get("id").asText(),code="INVALIDCSV-"+UUID.randomUUID();
        String header=String.join(",",ru.mirea.fitness.service.CsvService.HEADERS)+"\n";
        String row=code+","+memberId+",Test,Coach,2099-01-01,10:00,60,PLANNED,YOGA,true,tag\n";
        String invalid=header+row+row.replace(code,code+"-BAD").replace(",60,",",500,");
        JsonNode preview=read(mvc.perform(multipart("/api/bookings/import/preview").file(new MockMultipartFile("file",invalid.getBytes(java.nio.charset.StandardCharsets.UTF_8))).param("mode","NEW_ONLY").header("Authorization","Bearer "+admin))
            .andExpect(status().isOk()).andExpect(jsonPath("$.validRows").value(1)).andExpect(jsonPath("$.errorRows").value(1)).andReturn());
        postJson("/api/bookings/import/apply",Map.of("previewId",preview.get("previewId").asText()),admin,409);
        mvc.perform(get("/api/bookings").param("q",code).header("Authorization","Bearer "+admin)).andExpect(jsonPath("$.totalElements").value(0));
        JsonNode valid=read(mvc.perform(multipart("/api/bookings/import/preview").file(new MockMultipartFile("file",(header+row).getBytes(java.nio.charset.StandardCharsets.UTF_8))).param("mode","NEW_ONLY").header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andReturn());
        String editor=createRole("EDITOR");
        postJson("/api/bookings/import/apply",Map.of("previewId",valid.get("previewId").asText()),editor,403);
        tx.executeWithoutResult(status->{var p=previews.findById(UUID.fromString(valid.get("previewId").asText())).orElseThrow();p.expiresAt=Instant.now().minusSeconds(1);previews.save(p);});
        postJson("/api/bookings/import/apply",Map.of("previewId",valid.get("previewId").asText()),admin,409);
    }
    @Test void allBulkOperationsAndNumericComparisons() throws Exception {
        JsonNode b=booking();String id=b.get("id").asText();List<String> ids=List.of(id);
        postJson("/api/bookings/bulk",Map.of("ids",ids,"action","ADD_TAG","tag","bulk-tag"),admin,200);
        postJson("/api/bookings/bulk",Map.of("ids",ids,"action","REMOVE_TAG","tag","bulk-tag"),admin,200);
        postJson("/api/bookings/bulk",Map.of("ids",ids,"action","ARCHIVE"),admin,200);
        mvc.perform(get("/api/bookings").param("q",b.get("code").asText()).param("archived","true").header("Authorization","Bearer "+admin)).andExpect(jsonPath("$.totalElements").value(1));
        postJson("/api/bookings/bulk",Map.of("ids",ids,"action","RESTORE"),admin,200);
        postJson("/api/bookings/bulk",Map.of("ids",ids,"action","STATUS","status","CONFIRMED"),admin,200);
        for(String op:List.of("EQ","GTE","LTE"))mvc.perform(get("/api/bookings").param("q",b.get("code").asText()).param("duration","90").param("durationOp",op).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        for(String op:List.of("NE","GT","LT"))mvc.perform(get("/api/bookings").param("q",b.get("code").asText()).param("duration","90").param("durationOp",op).header("Authorization","Bearer "+admin)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }
}
