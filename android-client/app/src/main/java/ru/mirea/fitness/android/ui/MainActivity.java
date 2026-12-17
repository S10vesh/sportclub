package ru.mirea.fitness.android.ui;
import android.os.Bundle;
import android.content.Intent;
import android.widget.*;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.util.ClubRules;

public final class MainActivity extends ClubActivity {
    @Override public void onCreate(Bundle state){super.onCreate(state);if(!requireSession())return;draw();}
    private void draw(){screen("Спортклуб");toolbar.setNavigationIcon(null);ScrollView s=new ScrollView(this);LinearLayout box=column();s.addView(box);content.addView(s);
        text(box,"Рабочее пространство").setTextSize(26);text(box,user().name+"\n"+user().email);text(box,"Роли: "+user().roles.stream().map(r->ClubRules.label(r.name())).collect(java.util.stream.Collectors.joining(", ")));
        if(user().isClient()){
            button(box,"Купить абонемент",()->commerce("shop"));button(box,"Мои абонементы",()->commerce("memberships"));button(box,"Мои покупки",()->commerce("orders"));
        }else{
            button(box,"Аналитика",()->open(DashboardActivity.class));button(box,"Тренировки",()->open(BookingsActivity.class));button(box,"Клиенты",()->open(MembersActivity.class));
            if(user().isAdmin()){button(box,"Пользователи",()->admin("users"));button(box,"Журнал аудита",()->admin("audit"));button(box,"Продажи абонементов",()->commerce("sales"));}
        }
        button(box,"Сменить пароль",this::password);button(box,"Выйти",()->confirm("Выход","Завершить сессию на этом устройстве?",this::logout));
    }
    @Override protected void onResume(){super.onResume();if(!api().session().hasAccessToken()||user()==null)return;send(rest().me(),fresh->{boolean changed=!java.util.Objects.equals(user().roles,fresh.roles)||!java.util.Objects.equals(user().name,fresh.name)||!java.util.Objects.equals(user().email,fresh.email);api().session().setUser(fresh);if(fresh.mustChangePassword){loginScreen();return;}if(changed)draw();});}
    private void open(Class<?> c){startActivity(new Intent(this,c));}
    private void admin(String view){startActivity(new Intent(this,AdminActivity.class).putExtra("view",view));}
    private void commerce(String view){startActivity(new Intent(this,CommerceActivity.class).putExtra("view",view));}
    private void logout(){String token=api().session().refreshToken();send(api().publicApi().logout(new RefreshRequest(token)),r->{api().session().clear();loginScreen();},e->{api().session().clear();loginScreen();});}
    private void password(){LinearLayout box=column();EditText old=field(box,"Текущий пароль","",true),next=field(box,"Новый пароль","",true),repeat=field(box,"Повторите новый пароль","",true);
        form("Смена пароля",box,d->{String n=secret(next);String problem=ClubRules.passwordError(n);if(problem!=null)throw new IllegalArgumentException(problem);if(!n.equals(secret(repeat)))throw new IllegalArgumentException("Пароли не совпадают");d.getButton(-1).setEnabled(false);send(rest().password(body("currentPassword",secret(old),"newPassword",n)),r->{api().session().clear();d.dismiss();loginScreen();},e->{d.getButton(-1).setEnabled(true);error(e);});});
    }
}
