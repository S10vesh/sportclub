package ru.mirea.fitness.android.ui;
import android.os.Bundle;
import android.widget.*;
import androidx.recyclerview.widget.*;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import java.util.*;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.util.ClubRules;

/** Administrator user lifecycle and searchable audit history. */
public final class AdminActivity extends ClubActivity {
    private String view,q="";private int page;private TextView count;private EditText search;private RecyclerView list;private SwipeRefreshLayout swipe;
    @Override public void onCreate(Bundle state){super.onCreate(state);if(!requireSession())return;if(!user().isAdmin()){finish();return;}view=getIntent().getStringExtra("view");if(state!=null){page=state.getInt("page");q=state.getString("q","");}screen("audit".equals(view)?"Журнал аудита":"Пользователи");
        if("audit".equals(view)){search=field(content,"Поиск по событиям",q,false);button(content,"Найти",()->{q=value(search);page=0;load();});}else button(content,"Создать пользователя",()->edit(null));count=text(content,"");
        LinearLayout pages=new LinearLayout(this);content.addView(pages);Button previous=new Button(this),next=new Button(this);previous.setText("← Назад");next.setText("Далее →");pages.addView(previous,new LinearLayout.LayoutParams(0,-2,1));pages.addView(next,new LinearLayout.LayoutParams(0,-2,1));previous.setOnClickListener(v->{if(page>0){page--;load();}});next.setOnClickListener(v->{page++;load();});
        swipe=new SwipeRefreshLayout(this);list=new RecyclerView(this);list.setLayoutManager(new LinearLayoutManager(this));swipe.addView(list);content.addView(swipe,new LinearLayout.LayoutParams(-1,0,1));swipe.setOnRefreshListener(this::load);load();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("page",page);b.putString("q",q);}
    private boolean page(int total,int size,long elements){swipe.setRefreshing(false);if(size==0&&page>0&&page>=total){page=Math.max(0,total-1);load();return false;}count.setText("Страница "+(page+1)+" / "+Math.max(1,total)+" · всего "+elements);return true;}
    private void load(){swipe.setRefreshing(true);if("audit".equals(view))send(rest().audit(q,page,20),p->{if(!page(p.totalPages,p.content.size(),p.totalElements))return;list.setAdapter(new Rows<>(p.content,a->ClubRules.date(a.occurredAt)+" · "+a.eventType+"\n"+a.actor+"\n"+a.description,a->new com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle(a.eventType).setMessage(a.description+"\nОбъект: "+a.entityType+" / "+a.entityId+"\nCorrelation ID: "+a.correlationId).setPositiveButton("Закрыть",null).show(),null));},e->{swipe.setRefreshing(false);error(e);});
        else send(rest().users(page,20),p->{if(!page(p.totalPages,p.content.size(),p.totalElements))return;list.setAdapter(new Rows<>(p.content,u->u.name+"\n"+u.email+"\n"+u.roles.stream().map(r->ClubRules.label(r.name())).collect(java.util.stream.Collectors.joining(", "))+(u.active?" · Активен":" · Отключён"),this::edit,null));},e->{swipe.setRefreshing(false);error(e);});
    }
    private void edit(CurrentUser u){send(rest().members(),members->{LinearLayout box=column();EditText name=field(box,"Имя пользователя",u==null?"":u.name,false),email=field(box,"Email",u==null?"":u.email,false);List<CheckBox> roles=new ArrayList<>();for(Role r:Role.values())roles.add(check(box,ClubRules.label(r.name()),u==null?r==Role.VIEWER:u.roles.contains(r)));CheckBox active=check(box,"Активен",u==null||u.active);
        String[] labels=new String[members.size()+1];labels[0]="Без привязки";int chosen=0;for(int i=0;i<members.size();i++){labels[i+1]=members.get(i).fullName;if(u!=null&&members.get(i).id.equals(u.memberId))chosen=i+1;}Spinner member=select(box,"Карточка клиента (для роли Клиент)",labels,chosen);
        active.setEnabled(u!=null);
        EditText temporary=u==null?field(box,"Временный пароль","",true):null;
        if(u!=null)button(box,"Сбросить временный пароль",()->reset(u));
        form(u==null?"Новый пользователь":"Пользователь",box,d->{Set<String> selected=new LinkedHashSet<>();for(int i=0;i<roles.size();i++)if(roles.get(i).isChecked())selected.add(Role.values()[i].name());if(selected.isEmpty())throw new IllegalArgumentException("Выберите роль");if(selected.contains("CLIENT")&&(selected.size()!=1||member.getSelectedItemPosition()==0))throw new IllegalArgumentException("Роль Клиент используется отдельно и требует привязки к карточке");if(value(name).isEmpty()||!android.util.Patterns.EMAIL_ADDRESS.matcher(value(email)).matches())throw new IllegalArgumentException("Укажите имя и корректный email");
            var body=body("email",value(email),"name",value(name),"roles",selected);if(selected.contains("CLIENT"))body.put("memberId",members.get(member.getSelectedItemPosition()-1).id);if(u==null){String p=secret(temporary);String error=ClubRules.passwordError(p);if(error!=null)throw new IllegalArgumentException(error);body.put("temporaryPassword",p);}else{body.put("active",active.isChecked());body.put("version",u.version);}
            d.getButton(-1).setEnabled(false);send(u==null?rest().createUser(body):rest().updateUser(u.id,body),saved->{d.dismiss();load();},e->{d.getButton(-1).setEnabled(true);error(e);});
        });
    });}
    private void reset(CurrentUser u){LinearLayout box=column();EditText password=field(box,"Новый временный пароль","",true);form("Сброс пароля: "+u.email,box,d->{String p=secret(password);String problem=ClubRules.passwordError(p);if(problem!=null)throw new IllegalArgumentException(problem);d.getButton(-1).setEnabled(false);send(rest().resetPassword(u.id,body("temporaryPassword",p)),r->{u.version=r.version;u.mustChangePassword=r.mustChangePassword;d.dismiss();tell("Временный пароль установлен. Пользователь сменит его при входе.");load();},e->{d.getButton(-1).setEnabled(true);error(e);});});}
}
