package ru.mirea.fitness.android.ui;

import android.os.Bundle;
import android.content.Intent;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.textfield.TextInputEditText;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import retrofit2.*;
import ru.mirea.fitness.android.FitnessApp;
import ru.mirea.fitness.android.net.*;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.R;

/** Shared native view helpers and lifecycle-aware asynchronous transport. */
public abstract class ClubActivity extends AppCompatActivity {
    protected LinearLayout content;protected MaterialToolbar toolbar;private final List<Call<?>> calls=new ArrayList<>();
    protected final ExecutorService io=Executors.newSingleThreadExecutor();
    protected ApiProvider api(){return ((FitnessApp)getApplication()).api();}
    protected FitnessApi rest(){return api().secureApi();}
    protected CurrentUser user(){return api().session().user();}
    @Override public void onCreate(Bundle state){super.onCreate(state);if(!ru.mirea.fitness.android.BuildConfig.DEBUG)getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);}
    protected boolean requireSession(){if(!api().session().hasAccessToken()||user()==null){loginScreen();return false;}if(user().mustChangePassword){loginScreen();return false;}return true;}
    protected void loginScreen(){startActivity(new Intent(this,LoginActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));finish();}
    protected void screen(String title){
        setContentView(R.layout.activity_club);toolbar=findViewById(R.id.club_toolbar);content=findViewById(R.id.club_content);
        toolbar.setTitle(title);toolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);toolbar.setNavigationOnClickListener(v->getOnBackPressedDispatcher().onBackPressed());
    }
    protected LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),dp(8),dp(16),dp(12));return l;}
    protected int dp(int n){return (int)(n*getResources().getDisplayMetrics().density);}
    protected TextView text(LinearLayout parent,String value){TextView t=new TextView(this);t.setText(value);t.setTextSize(16);t.setPadding(0,dp(6),0,dp(6));parent.addView(t);return t;}
    protected MaterialButton button(LinearLayout parent,String title,Runnable action){MaterialButton b=new MaterialButton(this);b.setText(title);parent.addView(b,new LinearLayout.LayoutParams(-1,-2));b.setOnClickListener(v->action.run());return b;}
    protected EditText field(LinearLayout parent,String label,String value,boolean secret){
        TextInputLayout wrapper=new TextInputLayout(this);wrapper.setHint(label);wrapper.setPadding(0,dp(5),0,dp(5));
        TextInputEditText e=new TextInputEditText(this);e.setSingleLine(true);e.setSaveEnabled(false);e.setText(value==null?"":value);
        e.setInputType(secret?129:1);if(secret)wrapper.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        wrapper.addView(e,new LinearLayout.LayoutParams(-1,-2));parent.addView(wrapper);return e;
    }
    protected Spinner select(LinearLayout parent,String label,String[] values,int selected){text(parent,label);Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,values));s.setSelection(Math.max(0,selected));parent.addView(s,new LinearLayout.LayoutParams(-1,dp(48)));return s;}
    protected CheckBox check(LinearLayout parent,String label,boolean checked){CheckBox c=new CheckBox(this);c.setText(label);c.setChecked(checked);parent.addView(c);return c;}
    protected String value(EditText e){return e.getText().toString().trim();}
    protected String secret(EditText e){return e.getText().toString();}
    protected void tell(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    protected void error(String value){if(!isFinishing()&&!isDestroyed())new MaterialAlertDialogBuilder(this).setTitle("Не удалось выполнить действие").setMessage(value).setPositiveButton("Понятно",null).show();}
    protected void confirm(String title,String message,Runnable yes){new MaterialAlertDialogBuilder(this).setTitle(title).setMessage(message).setNegativeButton("Отмена",null).setPositiveButton("Подтвердить",(d,w)->yes.run()).show();}
    protected AlertDialog form(String title,LinearLayout body,Consumer<AlertDialog> submit){
        ScrollView scroll=new ScrollView(this);scroll.addView(body);AlertDialog d=new MaterialAlertDialogBuilder(this).setTitle(title).setView(scroll).setNegativeButton("Отмена",null).setPositiveButton("Сохранить",null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(b->{try{submit.accept(d);}catch(IllegalArgumentException ex){error(ex.getMessage());}}));d.show();return d;
    }
    protected static Map<String,Object> body(Object...pairs){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<pairs.length;i+=2)m.put((String)pairs[i],pairs[i+1]);return m;}
    protected <T> void send(Call<T> call,Consumer<T> ok){send(call,ok,this::error);}
    protected <T> void send(Call<T> call,Consumer<T> ok,Consumer<String> fail){
        calls.add(call);call.enqueue(new Callback<T>(){
            public void onResponse(Call<T> c,Response<T> r){calls.remove(c);if(isFinishing()||isDestroyed())return;
                if(r.isSuccessful()){ok.accept(r.body());return;}
                String message=ApiErrorUtil.message(r);if(r.code()==401&&!(ClubActivity.this instanceof LoginActivity)){api().session().clear();loginScreen();return;}fail.accept(message);
            }
            public void onFailure(Call<T> c,Throwable t){calls.remove(c);if(!c.isCanceled()&&!isFinishing()&&!isDestroyed())fail.accept(ApiErrorUtil.throwable(t));}
        });
    }
    protected <T> void background(Callable<T> task,Consumer<T> ok){io.submit(()->{try{T result=task.call();runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())ok.accept(result);});}catch(Exception e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())error("Не удалось обработать файл. Проверьте доступ и формат.");});}});}
    @Override protected void onDestroy(){for(Call<?> c:new ArrayList<>(calls))c.cancel();calls.clear();io.shutdownNow();super.onDestroy();}
}
