package ru.mirea.fitness.android.ui;
import android.widget.*;
import java.util.*;
import java.time.*;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.util.ClubRules;

/** A native form with reference data loaded from backend and version-preserving updates. */
final class BookingForms {
    static void edit(ClubActivity a,Booking b,Runnable done){a.send(a.rest().members(),members->{
        if(members.isEmpty()){a.error("Сначала администратор должен добавить клиента");return;}
        LinearLayout box=a.column();EditText code=a.field(box,"Код (латиница, цифры, _ или -)",b==null?"":b.code,false),name=a.field(box,"Название тренировки",b==null?"":b.trainingName,false),trainer=a.field(box,"Тренер",b==null?"":b.trainerName,false);
        String[] names=members.stream().map(Member::toString).toArray(String[]::new);int current=0;if(b!=null)for(int i=0;i<members.size();i++)if(members.get(i).id.equals(b.memberId))current=i;
        Spinner member=a.select(box,"Клиент",names,current),status=a.select(box,"Статус",Arrays.stream(ClubRules.STATUSES).map(ClubRules::label).toArray(String[]::new),b==null?0:Math.max(0,Arrays.asList(ClubRules.STATUSES).indexOf(b.status)));
        EditText date=a.field(box,"Дата ГГГГ-ММ-ДД",b==null?LocalDate.now().toString():b.trainingDate,false),time=a.field(box,"Время ЧЧ:ММ",b==null?"10:00":b.startTime,false),duration=a.field(box,"Длительность 30–240 минут",b==null?"60":""+b.durationMinutes,false),category=a.field(box,"Категория",b==null?"Фитнес":b.category,false),tags=a.field(box,"Теги через запятую",b==null||b.tags==null?"":String.join(", ",b.tags),false);duration.setInputType(2);CheckBox personal=a.check(box,"Персональная тренировка",b!=null&&b.personal);
        a.form(b==null?"Новая тренировка":"Изменение тренировки",box,d->{
            if(!a.value(code).matches("[A-Za-z0-9_-]{1,64}"))throw new IllegalArgumentException("Код: до 64 латинских букв, цифр, _ и -");
            for(EditText f:new EditText[]{name,trainer,category})if(a.value(f).isEmpty())throw new IllegalArgumentException("Заполните название, тренера и категорию");
            try{LocalDate.parse(a.value(date));LocalTime.parse(a.value(time));}catch(Exception e){throw new IllegalArgumentException("Дата: ГГГГ-ММ-ДД, время: ЧЧ:ММ");}
            Map<String,Object> r=ClubActivity.body("code",a.value(code),"memberId",members.get(member.getSelectedItemPosition()).id,"trainingName",a.value(name),"trainerName",a.value(trainer),"trainingDate",a.value(date),"startTime",a.value(time),"durationMinutes",ClubRules.duration(a.value(duration)),"status",ClubRules.STATUSES[status.getSelectedItemPosition()],"category",a.value(category),"personal",personal.isChecked(),"tags",ClubRules.tags(a.value(tags)));if(b!=null)r.put("version",b.version);
            d.getButton(-1).setEnabled(false);a.send(b==null?a.rest().createBooking(r):a.rest().updateBooking(b.id,r),saved->{d.dismiss();a.tell("Тренировка сохранена");done.run();},e->{d.getButton(-1).setEnabled(true);a.error(e);});
        });
    });}
}
