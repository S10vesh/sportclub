package ru.mirea.fitness.android.ui;

import android.os.Bundle;
import android.content.Intent;
import android.widget.*;
import com.google.android.material.button.MaterialButton;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.util.ClubRules;

/** Public login and email-confirmed registration. No password is persisted. */
public final class LoginActivity extends ClubActivity {
    private EditText email,password;private TextView status;private MaterialButton login;private boolean restoring;
    @Override public void onCreate(Bundle state){super.onCreate(state);draw();
        if(api().session().hasAccessToken()&&user()!=null){afterLogin();return;}
        if(api().session().hasRefreshToken()){
            restoring=true;login.setEnabled(false);status.setText("Восстанавливаем сессию…");
            send(api().publicApi().refresh(new RefreshRequest(api().session().refreshToken())),r->{restoring=false;api().session().apply(r);afterLogin();},e->{restoring=false;api().session().clear();login.setEnabled(true);status.setText("Войдите в аккаунт. "+e);});
        }
    }
    private void draw(){screen("Спортклуб · Вход");toolbar.setNavigationIcon(null);ScrollView scroll=new ScrollView(this);LinearLayout box=column();scroll.addView(box);content.addView(scroll);
        text(box,"С возвращением").setTextSize(28);text(box,"Войдите в учётную запись клуба");email=field(box,"Email","",false);email.setInputType(33);password=field(box,"Пароль","",true);status=text(box,"");status.setAccessibilityLiveRegion(1);
        login=button(box,"Войти",this::login);button(box,"Создать аккаунт клиента",this::register);
    }
    private void login(){if(restoring)return;String address=value(email),pass=secret(password);if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||pass.isEmpty()){status.setText("Введите email и пароль");return;}
        login.setEnabled(false);status.setText("Входим…");send(api().publicApi().login(new LoginRequest(address,pass)),r->{password.setText("");api().session().apply(r);afterLogin();},e->{login.setEnabled(true);status.setText(e);});
    }
    private void afterLogin(){if(user().mustChangePassword){forcePassword();return;}startActivity(new Intent(this,MainActivity.class));finish();}
    private void forcePassword(){
        LinearLayout box=column();text(box,"Перед работой необходимо сменить временный пароль.");EditText current=field(box,"Текущий временный пароль","",true),next=field(box,"Новый пароль","",true),repeat=field(box,"Повторите новый пароль","",true);
        var dialog=form("Смена временного пароля",box,d->{String p=secret(next);String problem=ClubRules.passwordError(p);if(problem!=null)throw new IllegalArgumentException(problem);if(!p.equals(secret(repeat)))throw new IllegalArgumentException("Пароли не совпадают");
            d.getButton(-1).setEnabled(false);send(rest().password(body("currentPassword",secret(current),"newPassword",p)),unused->{api().session().clear();d.dismiss();draw();tell("Пароль изменён. Войдите с новым паролем.");},e->{d.getButton(-1).setEnabled(true);error(e);});
        });dialog.setCancelable(false);dialog.getButton(-2).setOnClickListener(v->{api().session().clear();dialog.dismiss();draw();});
    }
    private void register(){
        LinearLayout box=column();EditText name=field(box,"ФИО","",false),phone=field(box,"Телефон","",false),address=field(box,"Email","",false),code=field(box,"6 цифр из письма","",false),pass=field(box,"Пароль","",true),repeat=field(box,"Повторите пароль","",true);
        phone.setInputType(3);address.setInputType(33);code.setInputType(2);TextView hint=text(box,"Подтвердите email перед созданием аккаунта.");String[] ticket={null},sentEmail={null};long[] nextSend={0};
        MaterialButton request=button(box,"Отправить код на почту",()->{});
        request.setOnClickListener(v->{String mail=value(address);if(!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()){error("Укажите корректный email");return;}if(System.currentTimeMillis()<nextSend[0]){error("Повторите отправку через минуту");return;}
            request.setEnabled(false);hint.setText("Отправляем письмо…");send(api().publicApi().sendCode(body("email",mail)),r->{ticket[0]=r.ticket;sentEmail[0]=mail;nextSend[0]=System.currentTimeMillis()+r.resendAfterSeconds*1000L;request.setEnabled(true);hint.setText("Код отправлен. Проверьте «Спам». Код действует 10 минут.");},e->{request.setEnabled(true);hint.setText(e);});
        });
        form("Регистрация клиента",box,d->{String p=secret(pass),mail=value(address);String problem=ClubRules.passwordError(p);if(problem!=null)throw new IllegalArgumentException(problem);if(!p.equals(secret(repeat)))throw new IllegalArgumentException("Пароли не совпадают");if(ticket[0]==null||!mail.equals(sentEmail[0]))throw new IllegalArgumentException("Отправьте код на указанный email");if(!value(code).matches("[0-9]{6}"))throw new IllegalArgumentException("Введите 6 цифр из письма");if(value(name).isEmpty()||!value(phone).matches("[+0-9() \\-]{7,30}"))throw new IllegalArgumentException("Заполните ФИО и телефон");
            d.getButton(-1).setEnabled(false);send(api().publicApi().register(body("fullName",value(name),"phone",value(phone),"email",mail,"password",p,"verificationTicket",ticket[0],"verificationCode",value(code))),u->{d.dismiss();email.setText(mail);password.setText("");tell("Аккаунт создан. Войдите с вашим паролем.");},e->{d.getButton(-1).setEnabled(true);error(e);});
        });
    }
}
