package ru.mirea.fitness.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.*;
import ru.mirea.fitness.domain.AuditEvent;
import ru.mirea.fitness.repository.AuditRepository;
import ru.mirea.fitness.security.CurrentUser;
import java.util.UUID;
@Service
public class AuditService {
    private final AuditRepository audit;
    public AuditService(AuditRepository audit) { this.audit=audit; }
    @Transactional public void record(String event,String entity,UUID id,String description) {
        String actor;
        try { actor=CurrentUser.get().email; } catch(Exception ignored) { actor="system"; }
        recordAs(actor,event,entity,id,description);
    }
    @Transactional public void recordAs(String actor,String event,String entity,UUID id,String description) {
        AuditEvent a=new AuditEvent();a.actor=actor;a.eventType=event;a.entityType=entity;a.entityId=id;
        a.description=description.length()>500?description.substring(0,500):description;
        var attrs=RequestContextHolder.getRequestAttributes();
        a.correlationId=attrs instanceof ServletRequestAttributes s?String.valueOf(s.getRequest().getAttribute("correlationId")):"startup";
        audit.save(a);
    }
}
