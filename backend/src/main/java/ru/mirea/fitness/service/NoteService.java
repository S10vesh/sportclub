package ru.mirea.fitness.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.repository.*;
import ru.mirea.fitness.security.CurrentUser;
import java.util.*;
@Service @Transactional(readOnly=true)
public class NoteService {
    private final NoteRepository notes;private final BookingService bookings;private final UserRepository users;private final AuditService audit;
    public NoteService(NoteRepository notes,BookingService bookings,UserRepository users,AuditService audit) {
        this.notes=notes;this.bookings=bookings;this.users=users;this.audit=audit;
    }
    public List<Api.NoteView> list(UUID bookingId) {
        bookings.entity(bookingId);return notes.findByBookingIdOrderByPinnedDescCreatedAtDesc(bookingId).stream().map(Api::note).toList();
    }
    @Transactional public Api.NoteView create(UUID bookingId,Api.NoteWrite r) {
        BookingNote n=new BookingNote();n.booking=bookings.entity(bookingId);
        n.author=users.findById(CurrentUser.get().id).orElseThrow(ApiException::unauthorized);n.text=r.text().trim();n.pinned=r.pinned();
        notes.saveAndFlush(n);audit.record("NOTE_CREATE","BOOKING",bookingId,"Добавлена заметка "+n.id);return Api.note(n);
    }
    @Transactional public Api.NoteView update(UUID bookingId,UUID id,Api.NoteWrite r) {
        BookingNote n=owned(bookingId,id);BookingService.checkVersion(n.version,r.version());
        n.text=r.text().trim();n.pinned=r.pinned();notes.flush();audit.record("NOTE_UPDATE","BOOKING",bookingId,"Изменена заметка "+id);return Api.note(n);
    }
    @Transactional public void delete(UUID bookingId,UUID id,long version) {
        BookingNote n=owned(bookingId,id);BookingService.checkVersion(n.version,version);notes.delete(n);
        audit.record("NOTE_DELETE","BOOKING",bookingId,"Удалена заметка "+id);
    }
    private BookingNote owned(UUID bookingId,UUID id) {
        BookingNote n=notes.findById(id).filter(note->note.booking.id.equals(bookingId)).orElseThrow(()->ApiException.missing("Заметка не найдена"));
        UserAccount current=CurrentUser.get();
        if(!n.author.id.equals(current.id) && !current.roles.contains(Role.ADMIN)) throw ApiException.forbidden("Изменять заметку может автор или администратор");
        return n;
    }
}
