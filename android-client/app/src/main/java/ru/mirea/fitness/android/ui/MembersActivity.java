package ru.mirea.fitness.android.ui;
import android.os.Bundle;
import android.widget.*;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import java.util.*;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.util.ClubRules;

public final class MembersActivity extends ClubActivity {
    private RecyclerView list;private SwipeRefreshLayout swipe;
    @Override public void onCreate(Bundle state){super.onCreate(state);if(!requireSession())return;screen("Клиенты");if(user().isAdmin())button(content,"Добавить клиента",()->edit(null));swipe=new SwipeRefreshLayout(this);list=new RecyclerView(this);list.setLayoutManager(new LinearLayoutManager(this));swipe.addView(list);content.addView(swipe,new LinearLayout.LayoutParams(-1,0,1));swipe.setOnRefreshListener(this::load);load();}
    private void load(){swipe.setRefreshing(true);send(rest().members(),members->{swipe.setRefreshing(false);list.setAdapter(new Rows<>(members,m->m.fullName+"\n"+m.phone+" · "+m.email+"\n"+ClubRules.label(m.membershipType)+(m.active?" · Активен":" · Отключён"),m->{if(user().isAdmin())edit(m);else tell(m.fullName);},null));},e->{swipe.setRefreshing(false);error(e);});}
    private void edit(Member m){LinearLayout box=column();EditText name=field(box,"ФИО",m==null?"":m.fullName,false),phone=field(box,"Телефон",m==null?"":m.phone,false),email=field(box,"Email",m==null?"":m.email,false);String[] types={"BASIC","PREMIUM","ANNUAL"};Spinner plan=select(box,"Абонемент",Arrays.stream(types).map(ClubRules::label).toArray(String[]::new),m==null?0:Arrays.asList(types).indexOf(m.membershipType));CheckBox active=check(box,"Активен",m==null||m.active);
        form(m==null?"Новый клиент":"Клиент",box,d->{if(value(name).isEmpty()||!value(phone).matches("[+0-9() \\-]{7,30}")||!android.util.Patterns.EMAIL_ADDRESS.matcher(value(email)).matches())throw new IllegalArgumentException("Заполните ФИО, корректный телефон и email");var body=body("fullName",value(name),"phone",value(phone),"email",value(email),"membershipType",types[plan.getSelectedItemPosition()],"active",active.isChecked());if(m!=null)body.put("version",m.version);d.getButton(-1).setEnabled(false);send(m==null?rest().createMember(body):rest().updateMember(m.id,body),r->{d.dismiss();load();},e->{d.getButton(-1).setEnabled(true);error(e);});});
    }
}
