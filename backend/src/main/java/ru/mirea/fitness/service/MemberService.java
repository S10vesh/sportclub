package ru.mirea.fitness.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.domain.Member;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.repository.MemberRepository;
import java.util.*;
@Service @Transactional(readOnly=true)
public class MemberService {
    private final MemberRepository members;private final AuditService audit;
    public MemberService(MemberRepository members,AuditService audit) { this.members=members;this.audit=audit; }
    public List<Api.MemberView> list() { return members.findAll(Sort.by("fullName").and(Sort.by("id"))).stream().map(Api::member).toList(); }
    @Transactional public Api.MemberView create(Api.MemberWrite r) {
        Member m=new Member();assign(m,r);members.saveAndFlush(m);audit.record("CREATE","MEMBER",m.uuid,m.fullName);return Api.member(m);
    }
    @Transactional public Api.MemberView update(UUID id,Api.MemberWrite r) {
        Member m=members.findByUuid(id).orElseThrow(()->ApiException.missing("Клиент не найден"));
        BookingService.checkVersion(m.version,r.version());assign(m,r);members.flush();
        audit.record("UPDATE","MEMBER",id,m.fullName+(m.active?" — включен":" — отключен"));return Api.member(m);
    }
    private void assign(Member m,Api.MemberWrite r) {
        m.fullName=r.fullName().trim();m.phone=r.phone().trim();m.email=r.email().trim().toLowerCase(Locale.ROOT);
        m.membershipType=r.membershipType();m.active=r.active();
    }
}
