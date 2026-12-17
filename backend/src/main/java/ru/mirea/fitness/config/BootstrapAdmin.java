package ru.mirea.fitness.config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.domain.Role;
import ru.mirea.fitness.repository.UserRepository;
import ru.mirea.fitness.security.Passwords;
import ru.mirea.fitness.service.AuditService;
import java.util.Locale;
@Configuration
public class BootstrapAdmin {
    @Bean ApplicationRunner bootstrap(UserRepository users,PasswordEncoder encoder,TransactionTemplate tx,AuditService audit,
        @Value("${app.bootstrap.email}") String email,@Value("${app.bootstrap.name}") String name,@Value("${app.bootstrap.password}") String password) {
        return args->tx.executeWithoutResult(status->{
            if(users.count()!=0) return;
            Passwords.validate(password);
            UserAccount u=new UserAccount();u.email=email.trim().toLowerCase(Locale.ROOT);u.name=name;
            u.passwordHash=encoder.encode(password);u.roles.add(Role.ADMIN);users.saveAndFlush(u);
            audit.recordAs("system","BOOTSTRAP","USER",u.id,"Создан первый администратор с временным паролем");
        });
    }
}
