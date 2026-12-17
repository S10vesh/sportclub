package ru.mirea.fitness.android.ui;
import android.os.Bundle;
import android.widget.*;
import ru.mirea.fitness.android.model.ApiModels.*;
import ru.mirea.fitness.android.util.ClubRules;

public final class BookingDetailActivity extends ClubActivity {
    private String id;private Booking booking;private LinearLayout box,notes;
    @Override public void onCreate(Bundle state){super.onCreate(state);if(!requireSession())return;id=getIntent().getStringExtra("id");screen("Карточка тренировки");load();}
    private void load(){send(rest().booking(id),b->{booking=b;content.removeAllViews();ScrollView scroll=new ScrollView(this);box=column();scroll.addView(box);content.addView(scroll);
        text(box,b.trainingName).setTextSize(25);text(box,"Код: "+b.code+"\nКлиент: "+b.memberName+"\nТренер: "+b.trainerName+"\nДата: "+b.trainingDate+" "+b.startTime+"\nДлительность: "+b.durationMinutes+" мин\nСтатус: "+ClubRules.label(b.status)+"\nКатегория: "+b.category+"\nПерсональная: "+(b.personal?"Да":"Нет")+"\nНагрузка: "+ClubRules.label(b.loadLevel)+"\nТеги: "+(b.tags==null?"—":String.join(", ",b.tags))+"\nАрхив: "+(b.archived?"Да":"Нет")+"\nВерсия: "+b.version);
        button(box,"Обновить",this::load);
        if(user().canEdit()){
            if(!b.archived)button(box,"Редактировать",()->BookingForms.edit(this,b,this::load));
            button(box,b.archived?"Восстановить":"В архив",()->confirm(b.archived?"Восстановление":"Архивирование",b.trainingName,()->{if(b.archived)send(rest().restore(id,body("version",b.version)),r->load());else send(rest().archive(id,b.version),r->load());}));
            if(user().isAdmin()&&b.archived)button(box,"Удалить навсегда",()->confirm("Необратимое удаление","Удалить тренировку и её заметки?",()->send(rest().delete(id,b.version),r->{tell("Тренировка удалена");finish();})));
        }
        text(box,"Заметки").setTextSize(22);if(user().canEdit())button(box,"Добавить заметку",()->note(null));notes=column();box.addView(notes);loadNotes();
    });}
    private void loadNotes(){send(rest().notes(id),list->{notes.removeAllViews();if(list.isEmpty())text(notes,"Заметок пока нет");for(Note n:list){LinearLayout card=column();notes.addView(card);text(card,(n.pinned?"📌 ":"")+n.text);text(card,n.authorName+" · "+ClubRules.date(n.createdAt));
            if(user().canEdit()&&(user().isAdmin()||user().id.equals(n.authorId))){button(card,"Изменить заметку",()->note(n));button(card,"Удалить заметку",()->confirm("Удаление заметки",n.text,()->send(rest().deleteNote(id,n.id,n.version),r->loadNotes())));}
        }});}
    private void note(Note n){LinearLayout form=column();EditText value=field(form,"Текст заметки",n==null?"":n.text,false);value.setSingleLine(false);value.setMinLines(3);CheckBox pinned=check(form,"Закрепить",n!=null&&n.pinned);
        form(n==null?"Новая заметка":"Изменить заметку",form,d->{String t=value(value);if(t.isEmpty()||t.length()>2000)throw new IllegalArgumentException("Заметка: от 1 до 2000 символов");var body=body("text",t,"pinned",pinned.isChecked());if(n!=null)body.put("version",n.version);d.getButton(-1).setEnabled(false);send(n==null?rest().createNote(id,body):rest().updateNote(id,n.id,body),r->{d.dismiss();loadNotes();},e->{d.getButton(-1).setEnabled(true);error(e);});});
    }
}
