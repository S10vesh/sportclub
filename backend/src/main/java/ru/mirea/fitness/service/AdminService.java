package ru.mirea.fitness.service;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.filter.*;
import ru.mirea.fitness.repository.*;
import ru.mirea.fitness.security.*;
import java.util.*;
@Service @Transactional(readOnly=true)
public class AdminService {
    private final UserRepository users;private final RefreshRepository sessions;private final AuditRepository events;
    private final PasswordEncoder encoder;private final AuditService audit;
    private final MemberRepository members;
    public AdminService(UserRepository users,RefreshRepository sessions,AuditRepository events,PasswordEncoder encoder,AuditService audit,MemberRepository members) {
        this.users=users;this.sessions=sessions;this.events=events;this.encoder=encoder;this.audit=audit;this.members=members;
    }
    public Api.PageView<Api.UserView> users(int page,int size,String sort) {
        return Api.PageView.of(users.findAll(Paging.of(page,size,sort,Set.of("email","name","active"))).map(Api::user));
    }
    @Transactional public Api.UserView create(Api.UserCreate r) {
        Passwords.validate(r.temporaryPassword());
        UserAccount u=new UserAccount();u.email=r.email().trim().toLowerCase(Locale.ROOT);u.name=r.name().trim();
        u.passwordHash=encoder.encode(r.temporaryPassword());linkClient(u,r.roles(),r.memberId());u.roles.addAll(r.roles());users.saveAndFlush(u);
        audit.record("USER_CREATE","USER",u.id,u.email);return Api.user(u);
    }
    @Transactional public Api.UserView update(UUID id,Api.UserUpdate r) {
        UserAccount u=users.lockById(id).orElseThrow(()->ApiException.missing("Пользователь не найден"));
        BookingService.checkVersion(u.version,r.version());
        if(id.equals(CurrentUser.get().id) && (!r.active() || !r.roles().contains(Role.ADMIN)))
            throw ApiException.bad("Нельзя отключить себя или снять свою роль ADMIN");
        u.email=r.email().trim().toLowerCase(Locale.ROOT);u.name=r.name().trim();linkClient(u,r.roles(),r.memberId());u.roles.clear();u.roles.addAll(r.roles());
        u.active=r.active();u.authVersion++;sessions.revokeAll(id);users.flush();audit.record("USER_UPDATE","USER",id,u.email);return Api.user(u);
    }
    @Transactional public Api.UserView reset(UUID id,Api.PasswordReset r) {
        Passwords.validate(r.temporaryPassword());
        UserAccount u=users.lockById(id).orElseThrow(()->ApiException.missing("Пользователь не найден"));
        if(encoder.matches(r.temporaryPassword(),u.passwordHash)) throw ApiException.bad("Временный пароль должен отличаться от прежнего");
        u.passwordHash=encoder.encode(r.temporaryPassword());u.mustChangePassword=true;u.authVersion++;u.failedAttempts=0;u.lockedUntil=null;
        sessions.revokeAll(id);users.flush();audit.record("PASSWORD_RESET","USER",id,u.email);return Api.user(u);
    }
    private void linkClient(UserAccount u,Set<Role> roles,UUID memberId) {
        if(roles.contains(Role.CLIENT)) {
            if(roles.size()!=1) throw ApiException.bad("Роль CLIENT нельзя совмещать с ролями сотрудников");
            UUID target=memberId!=null?memberId:u.member==null?null:u.member.uuid;
            if(target==null) throw ApiException.bad("Для роли CLIENT выберите клиента из справочника");
            var member=members.findByUuid(target).orElseThrow(()->ApiException.bad("Клиент не найден"));
            if(u.member!=null && !u.member.uuid.equals(target)) throw ApiException.bad("Нельзя перенести учетную запись с покупками на другого клиента");
            users.findByMemberUuid(target).filter(other->!other.id.equals(u.id)).ifPresent(other->{throw ApiException.conflict("У этого клиента уже есть учетная запись");});
            u.member=member;
        } else if(u.member!=null) throw ApiException.bad("Клиентский аккаунт нельзя превратить в учетную запись сотрудника; создайте отдельную");
        else if(memberId!=null) throw ApiException.bad("Связь с клиентом задается только для роли CLIENT");
    }
    public Api.PageView<Api.AuditView> audit(String q,int page,int size,String sort) {
        if(q!=null && q.length()>120) throw ApiException.bad("Поисковая строка слишком длинная");
        Specification<AuditEvent> spec=(r,c,b)->q==null || q.isBlank()?b.conjunction():b.or(
            b.like(b.lower(r.get("actor")),BookingFilter.like(q),'\\'),b.like(b.lower(r.get("eventType")),BookingFilter.like(q),'\\'),
            b.like(b.lower(r.get("description")),BookingFilter.like(q),'\\'),b.like(b.lower(r.get("entityType")),BookingFilter.like(q),'\\'),
            b.like(b.lower(r.get("correlationId")),BookingFilter.like(q),'\\'));
        return Api.PageView.of(events.findAll(spec,Paging.of(page,size,sort,Set.of("occurredAt","actor","eventType","entityType"))).map(Api::audit));
    }
}
