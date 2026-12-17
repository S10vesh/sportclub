package ru.mirea.fitness.service;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.dto.*;
import ru.mirea.fitness.error.ApiException;
import ru.mirea.fitness.repository.*;
import ru.mirea.fitness.security.Passwords;
import java.util.Locale;
@Service
public class ClientRegistrationService {
    private final UserRepository users;private final MemberRepository members;private final PasswordEncoder encoder;private final AuditService audit;
    public ClientRegistrationService(UserRepository users,MemberRepository members,PasswordEncoder encoder,AuditService audit) {
        this.users=users;this.members=members;this.encoder=encoder;this.audit=audit;
    }
    @Transactional public Api.UserView register(ClientApi.Register r) {
        Passwords.validate(r.password());String email=r.email().trim().toLowerCase(Locale.ROOT);
        if(users.findByEmail(email).isPresent() || members.existsByEmail(email) || members.existsByPhone(r.phone().trim()))
            throw ApiException.conflict("Email или телефон уже используется. Для существующего клиента учетную запись подключает администратор");
        Member m=new Member();m.fullName=r.fullName().trim();m.email=email;m.phone=r.phone().trim();m.membershipType="BASIC";members.saveAndFlush(m);
        UserAccount u=new UserAccount();u.name=m.fullName;u.email=email;u.passwordHash=encoder.encode(r.password());
        u.roles.add(Role.CLIENT);u.member=m;u.mustChangePassword=false;users.saveAndFlush(u);
        audit.recordAs(email,"CLIENT_REGISTER","USER",u.id,"Создан личный кабинет клиента");
        return Api.user(u);
    }
}
