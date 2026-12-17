package ru.mirea.fitness.service;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.filter.*;
import ru.mirea.fitness.repository.*;
import java.util.*;
@Service
@Transactional(readOnly=true)
public class BookingService {
    private final BookingRepository bookings;private final MemberRepository members;private final NoteRepository notes;
    private final AuditService audit;private final boolean permanent;
    public static final Set<String> SORTS=Set.of("code","trainingName","trainerName","trainingDate","durationMinutes","status","createdAt","updatedAt");
    public BookingService(BookingRepository bookings,MemberRepository members,NoteRepository notes,AuditService audit,
            @Value("${app.permanent-delete-enabled}") boolean permanent) {
        this.bookings=bookings;this.members=members;this.notes=notes;this.audit=audit;this.permanent=permanent;
    }
    public Api.PageView<Api.BookingView> list(BookingQuery query,int page,int size,String sort) {
        return Api.PageView.of(bookings.findAll(BookingFilter.of(query),Paging.of(page,size,sort,SORTS)).map(Api::booking));
    }
    public Api.BookingView get(UUID id) { return Api.booking(entity(id)); }
    public Booking entity(UUID id) { return bookings.findById(id).orElseThrow(()->ApiException.missing("Запись на тренировку не найдена")); }
    @Transactional public Api.BookingView create(Api.BookingWrite request) {
        if(bookings.findByCode(request.code()).isPresent()) throw ApiException.conflict("Код записи уже используется");
        Booking b=new Booking();assign(b,request);bookings.saveAndFlush(b);
        audit.record("CREATE","BOOKING",b.id,"Создана запись "+b.code);return Api.booking(b);
    }
    @Transactional public Api.BookingView update(UUID id,Api.BookingWrite request) {
        Booking b=entity(id);checkVersion(b.version,request.version());
        if(b.archived) throw ApiException.conflict("Сначала восстановите запись из архива");
        bookings.findByCode(request.code()).filter(other->!other.id.equals(id)).ifPresent(other->{throw ApiException.conflict("Код записи уже используется");});
        assign(b,request);bookings.flush();audit.record("UPDATE","BOOKING",id,"Изменена запись "+b.code);return Api.booking(b);
    }
    public static void validateSchedule(Booking b,Api.BookingWrite r) {
        if(b.status==BookingStatus.COMPLETED && r.status()!=BookingStatus.COMPLETED)
            throw ApiException.conflict("Статус завершенной тренировки изменять нельзя");
        var starts=r.trainingDate().atTime(r.startTime());
        var now=java.time.LocalDateTime.now(java.time.ZoneId.of("Europe/Moscow"));
        if(r.status()==BookingStatus.COMPLETED && starts.isAfter(now))
            throw ApiException.bad("Будущую тренировку нельзя отметить завершенной");
        if((r.status()==BookingStatus.PLANNED || r.status()==BookingStatus.CONFIRMED) && starts.isBefore(now) &&
           (b.id==null || !r.trainingDate().equals(b.trainingDate) || !r.startTime().equals(b.startTime)))
            throw ApiException.bad("Новую тренировку нужно планировать на будущее");
    }
    private void assign(Booking b,Api.BookingWrite r) {
        validateSchedule(b,r);
        Member m=members.findByUuid(r.memberId()).orElseThrow(()->ApiException.bad("Клиент не найден"));
        if(!m.active && (b.member==null || !b.member.uuid.equals(m.uuid))) throw ApiException.bad("Нельзя выбрать отключенного клиента");
        b.code=r.code();b.member=m;b.trainingName=r.trainingName().trim();b.trainerName=r.trainerName().trim();
        b.trainingDate=r.trainingDate();b.startTime=r.startTime();b.durationMinutes=r.durationMinutes();b.status=r.status();
        b.category=r.category().trim();b.personal=r.personal();b.tags.clear();
        r.tags().forEach(t->b.tags.add(t.trim()));
    }
    @Transactional public Api.BookingView archive(UUID id,long version,boolean archived) {
        Booking b=entity(id);checkVersion(b.version,version);b.archived=archived;bookings.flush();
        audit.record(archived?"ARCHIVE":"RESTORE","BOOKING",id,b.code);return Api.booking(b);
    }
    @Transactional public void permanentDelete(UUID id,long version) {
        if(!permanent) throw ApiException.forbidden("Окончательное удаление отключено параметром PERMANENT_DELETE_ENABLED");
        Booking b=entity(id);checkVersion(b.version,version);
        if(!b.archived) throw ApiException.conflict("Окончательное удаление разрешено только из архива");
        notes.deleteByBookingId(id);bookings.delete(b);bookings.flush();audit.record("PERMANENT_DELETE","BOOKING",id,b.code);
    }
    @Transactional public void bulkOne(UUID id,Api.Bulk request) {
        Booking b=entity(id);
        switch(request.action()) {
            case ARCHIVE -> b.archived=true;
            case RESTORE -> b.archived=false;
            case STATUS -> {
                editable(b);
                if(b.status==BookingStatus.COMPLETED && request.status()!=BookingStatus.COMPLETED)
                    throw ApiException.conflict("Статус завершенной тренировки изменять нельзя");
                if(request.status()==BookingStatus.COMPLETED && b.trainingDate.atTime(b.startTime).isAfter(java.time.LocalDateTime.now(java.time.ZoneId.of("Europe/Moscow"))))
                    throw ApiException.bad("Будущую тренировку нельзя отметить завершенной");
                b.status=request.status();
            }
            case ADD_TAG -> { editable(b); if(b.tags.size()>=20 && !b.tags.contains(request.tag().trim())) throw ApiException.bad("Максимум 20 тегов");b.tags.add(request.tag().trim()); }
            case REMOVE_TAG -> { editable(b);b.tags.remove(request.tag().trim()); }
        }
        // Collection-only updates also advance updatedAt and the optimistic version.
        b.updatedAt=java.time.LocalDateTime.now(java.time.Clock.systemUTC());
        bookings.flush();audit.record("BULK_"+request.action(),"BOOKING",id,b.code);
    }
    private void editable(Booking b) { if(b.archived) throw ApiException.conflict("Запись находится в архиве"); }
    public List<Api.BookingView> export(BookingQuery query,String sort) {
        var spec=BookingFilter.of(query);
        if(bookings.count(spec)>10000) throw ApiException.bad("Экспорт ограничен 10000 строками. Уточните фильтр");
        return bookings.findAll(spec,Paging.of(0,100,sort,SORTS).getSort()).stream().map(Api::booking).toList();
    }
    public Api.Analytics analytics() {
        var all=bookings.findAll();long archived=0,personal=0,sum=0;
        Map<String,Long> byMember=new TreeMap<>(),byStatus=new TreeMap<>(),byLoad=new TreeMap<>();
        for(Booking b:all) {
            if(b.archived) archived++;if(b.personal) personal++;sum+=b.durationMinutes;
            byMember.merge(b.member.fullName+" ["+b.member.uuid+"]",1L,Long::sum);
            byStatus.merge(b.status.name(),1L,Long::sum);byLoad.merge(b.loadLevel().name(),1L,Long::sum);
        }
        return new Api.Analytics(all.size(),all.size()-archived,archived,personal,all.isEmpty()?0:(double)sum/all.size(),byMember,byStatus,byLoad);
    }
    public static void checkVersion(long actual,Long expected) {
        if(expected==null) throw ApiException.bad("Требуется version");
        if(actual!=expected) throw ApiException.conflict("Запись уже изменена. Обновите данные и повторите");
    }
}
