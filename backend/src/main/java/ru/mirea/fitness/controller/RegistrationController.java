package ru.mirea.fitness.controller;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fitness.dto.*;
import ru.mirea.fitness.service.*;
import ru.mirea.fitness.security.LoginLimiter;
@RestController @RequestMapping("/api/auth")
public class RegistrationController {
    private final ClientRegistrationService clients;
    private final EmailVerificationService verification;
    private final LoginLimiter limiter;
    public RegistrationController(ClientRegistrationService clients, EmailVerificationService verification, LoginLimiter limiter) {
        this.clients=clients; this.verification=verification; this.limiter=limiter;
    }
    @PostMapping("/register/send-code")
    public ClientApi.CodeSent send(@Valid @RequestBody ClientApi.SendCode request, HttpServletRequest http) {
        limiter.check("mail:"+http.getRemoteAddr());
        return new ClientApi.CodeSent(verification.send(request.email()),600,60);
    }
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public Api.UserView register(@Valid @RequestBody ClientApi.Register r) {
        return verification.verifyAndSave(r.verificationTicket(),r.email(),r.verificationCode(),()->clients.register(r));
    }
}
