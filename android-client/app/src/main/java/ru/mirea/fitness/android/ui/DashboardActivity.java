package ru.mirea.fitness.android.ui;
import android.os.Bundle;
import android.widget.*;
import java.util.*;
import ru.mirea.fitness.android.util.ClubRules;
public final class DashboardActivity extends ClubActivity {
    @Override public void onCreate(Bundle state){super.onCreate(state);if(!requireSession())return;screen("Аналитика");load();}
    private void load(){content.removeAllViews();button(content,"Обновить",this::load);send(rest().analytics(),a->{ScrollView scroll=new ScrollView(this);LinearLayout box=column();scroll.addView(box);content.addView(scroll);
        text(box,"Всего тренировок: "+a.total).setTextSize(24);text(box,"Активных: "+a.active+"\nВ архиве: "+a.archived+"\nПерсональных: "+a.personal+"\nСредняя длительность: "+String.format(Locale.forLanguageTag("ru"),"%.1f мин",a.averageDuration));
        group(box,"По клиентам",a.byMember);group(box,"По статусам",a.byStatus);group(box,"По нагрузке",a.byLoadLevel);
    });}
    private void group(LinearLayout box,String title,Map<String,Long> data){text(box,title).setTextSize(22);if(data==null||data.isEmpty())text(box,"Нет данных");else data.forEach((k,v)->text(box,ClubRules.label(k)+": "+v));}
}
