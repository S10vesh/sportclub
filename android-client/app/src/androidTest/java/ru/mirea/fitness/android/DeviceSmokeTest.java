package ru.mirea.fitness.android;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.core.app.ActivityScenario;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.pressBack;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.*;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.ui.*;

/** Real-emulator smoke against local KR3. Inputs are temporary test-account arguments, never real credentials in source. */
@RunWith(AndroidJUnit4.class)
public class DeviceSmokeTest {
    private FitnessApp app;private String email,password;
    @Before public void setup(){app=(FitnessApp)InstrumentationRegistry.getInstrumentation().getTargetContext().getApplicationContext();var args=InstrumentationRegistry.getArguments();email=args.getString("email");password=args.getString("password");Assert.assertNotNull("Provide a temporary test email",email);Assert.assertNotNull(password);app.api().session().clear();}
    private void waitFor(String label)throws Exception{long until=System.currentTimeMillis()+20000;while(true){try{onView(withText(label)).check(matches(isDisplayed()));return;}catch(AssertionError|androidx.test.espresso.NoMatchingViewException e){if(System.currentTimeMillis()>until)throw e;Thread.sleep(200);}}}
    private void waitForContains(String label)throws Exception{long until=System.currentTimeMillis()+20000;while(true){try{onView(withText(containsString(label))).check(matches(isDisplayed()));return;}catch(AssertionError|androidx.test.espresso.NoMatchingViewException e){if(System.currentTimeMillis()>until)throw e;Thread.sleep(200);}}}
    @Test public void loginScreensAndEncryptedSessionRestore()throws Exception{
        try(var scenario=ActivityScenario.launch(LoginActivity.class)){
            onView(withHint("Email")).perform(replaceText(email));onView(withHint("Пароль")).perform(replaceText(password),closeSoftKeyboard());onView(withText("Войти")).perform(click());waitFor("Рабочее пространство");
            Assert.assertTrue(app.api().session().hasRefreshToken());Assert.assertTrue(app.api().session().hasAccessToken());
            var preferences=app.getSharedPreferences("fitness_club_secure_session",0);String encrypted=preferences.getString("refresh_ciphertext",null);Assert.assertNotNull(encrypted);Assert.assertNotEquals(app.api().session().refreshToken(),encrypted);
            onView(withText("Аналитика")).perform(scrollTo(),click());waitFor("Обновить");pressBack();
            onView(withText("Тренировки")).perform(scrollTo(),click());waitFor("Массовые действия");pressBack();
            onView(withText("Клиенты")).perform(scrollTo(),click());waitFor("Добавить клиента");pressBack();
            onView(withText("Пользователи")).perform(scrollTo(),click());waitFor("Создать пользователя");pressBack();
            onView(withText("Журнал аудита")).perform(scrollTo(),click());waitFor("Найти");pressBack();
        }
        String before=app.api().session().refreshToken();
        // Simulate loss of process-memory access state, preserving only encrypted persistent refresh state.
        app.api().session().setUser(null);
        try(var restored=ActivityScenario.launch(LoginActivity.class)){waitFor("Рабочее пространство");Assert.assertNotEquals(before,app.api().session().refreshToken());}
    }
    @Test public void realBookingRoundTripNotesBulkAndCsvPreview()throws Exception{
        var provider=app.api();var auth=provider.publicApi().login(new LoginRequest(email,password)).execute();Assert.assertTrue(auth.isSuccessful());provider.session().apply(auth.body());var api=provider.secureApi();
        var members=api.members().execute().body();Assert.assertNotNull(members);Assert.assertFalse(members.isEmpty());String code="ANDROID_"+UUID.randomUUID().toString().substring(0,8);
        Map<String,Object> payload=new LinkedHashMap<>();payload.put("code",code);payload.put("memberId",members.get(0).id);payload.put("trainingName","Проверка Android");payload.put("trainerName","Тест Тренер");payload.put("trainingDate","2027-01-15");payload.put("startTime","10:00");payload.put("durationMinutes",60);payload.put("status","PLANNED");payload.put("category","Проверка");payload.put("personal",true);payload.put("tags",List.of("android-test"));
        Booking booking=api.createBooking(payload).execute().body();Assert.assertNotNull(booking);
        try{
            try(var s=ActivityScenario.launch(new android.content.Intent(app,BookingDetailActivity.class).putExtra("id",booking.id))){waitFor("Проверка Android");}
            payload.put("version",booking.version);payload.put("durationMinutes",90);booking=api.updateBooking(booking.id,payload).execute().body();Assert.assertNotNull(booking);Assert.assertEquals("INTENSE",booking.loadLevel);
            var note=api.createNote(booking.id,Map.of("text","Проверка заметки","pinned",true)).execute().body();Assert.assertNotNull(note);var changed=api.updateNote(booking.id,note.id,Map.of("text","Изменённая заметка","pinned",false,"version",note.version)).execute().body();Assert.assertNotNull(changed);Assert.assertTrue(api.deleteNote(booking.id,note.id,changed.version).execute().isSuccessful());
            var bulk=api.bulk(Map.of("ids",List.of(booking.id),"action","ADD_TAG","tag","проверено")).execute().body();Assert.assertNotNull(bulk);Assert.assertEquals(1,bulk.succeeded.size());
            var exported=api.export(Map.of("q",code)).execute();Assert.assertTrue(exported.isSuccessful());byte[] csv;try(var body=exported.body()){Assert.assertNotNull(body);csv=body.bytes();}Assert.assertTrue(csv.length>0);
            var part=okhttp3.MultipartBody.Part.createFormData("file","test.csv",okhttp3.RequestBody.create(okhttp3.MediaType.parse("text/csv"),csv));var preview=api.preview("UPSERT",part).execute().body();Assert.assertNotNull(preview);Assert.assertEquals(0,preview.errorRows);
            Assert.assertTrue(api.applyImport(Map.of("previewId",preview.previewId)).execute().isSuccessful());
            booking=api.booking(booking.id).execute().body();var archived=api.archive(booking.id,booking.version).execute().body();Assert.assertTrue(archived.archived);var restored=api.restore(booking.id,Map.of("version",archived.version)).execute().body();Assert.assertFalse(restored.archived);
        }finally{var current=api.booking(booking.id).execute().body();if(current!=null){if(!current.archived)current=api.archive(current.id,current.version).execute().body();Assert.assertTrue("Enable local permanent delete for fixture cleanup",api.delete(current.id,current.version).execute().isSuccessful());}}
    }
    @Test public void clientMenuAndRealSandboxQr()throws Exception{
        var provider=app.api();var admin=provider.publicApi().login(new LoginRequest(email,password)).execute().body();Assert.assertNotNull(admin);provider.session().apply(admin);var api=provider.secureApi();
        String suffix=UUID.randomUUID().toString().substring(0,8),clientEmail="android-client-"+suffix+"@example.org",initial="Aa1!"+UUID.randomUUID(),next="Bb2!"+UUID.randomUUID();
        var member=api.createMember(Map.of("fullName","Клиент Android Тест","phone","+79"+String.format(java.util.Locale.ROOT,"%09d",Math.abs(System.nanoTime()%1000000000)),"email",clientEmail,"membershipType","BASIC","active",true)).execute().body();Assert.assertNotNull(member);
        var client=api.createUser(Map.of("email",clientEmail,"name","Клиент Android Тест","roles",List.of("CLIENT"),"memberId",member.id,"temporaryPassword",initial)).execute().body();Assert.assertNotNull(client);
        try(var out=app.openFileOutput("device-fixtures.json",0)){out.write(new com.google.gson.Gson().toJson(Map.of("clientId",client.id,"memberId",member.id)).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        var first=provider.publicApi().login(new LoginRequest(clientEmail,initial)).execute().body();provider.session().apply(first);Assert.assertTrue(api.password(Map.of("currentPassword",initial,"newPassword",next)).execute().isSuccessful());
        var auth=provider.publicApi().login(new LoginRequest(clientEmail,next)).execute().body();provider.session().apply(auth);var catalog=api.catalog().execute().body();Assert.assertNotNull(catalog);Assert.assertTrue(catalog.paymentsConfigured);String plan=catalog.plans.get(0).name;
        try(var scenario=ActivityScenario.launch(MainActivity.class)){
            onView(withText("Пользователи")).check(doesNotExist());onView(withText("Тренировки")).check(doesNotExist());
            onView(withText("Купить абонемент")).perform(scrollTo(),click());waitFor(plan);
            for(int attempt=0;attempt<3;attempt++){onView(allOf(withText("Купить"),hasSibling(withText(plan)))).perform(scrollTo(),click());try{waitFor("Открыть тестовую оплату");break;}catch(AssertionError|androidx.test.espresso.NoMatchingViewException failure){if(attempt==2)throw failure;onView(withText("Понятно")).perform(click());}}
            long until=System.currentTimeMillis()+20000;while(true){try{onView(withContentDescription("QR-ссылка на тестовую оплату ЮKassa")).check((v,e)->{if(e!=null)throw e;Assert.assertNotNull(((android.widget.ImageView)v).getDrawable());});break;}catch(AssertionError e){if(System.currentTimeMillis()>until)throw e;Thread.sleep(200);}}
            android.graphics.Bitmap screenshot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();if(screenshot!=null)try(var out=app.openFileOutput("device-qr.png",0)){screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}
            onView(withText("Проверить оплату")).perform(scrollTo(),click());pressBack();pressBack();onView(withText("Мои покупки")).perform(scrollTo(),click());waitForContains("Ожидает оплаты");
        }finally{provider.session().apply(admin);var profile=auth.user;api.updateUser(profile.id,Map.of("email",profile.email,"name",profile.name,"roles",List.of("CLIENT"),"memberId",member.id,"active",false,"version",profile.version)).execute();}
    }
}
