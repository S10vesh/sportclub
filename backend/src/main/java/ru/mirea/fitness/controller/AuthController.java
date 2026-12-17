package ru.mirea.fitness.controller;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import ru.mirea.fitness.dto.Api;
import ru.mirea.fitness.security.CurrentUser;
import ru.mirea.fitness.service.AuthService;
import java.time.Duration;
import java.util.Map;
@RestController @RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;private final boolean secure;
    public AuthController(AuthService auth,@Value("${app.cookie-secure}") boolean secure) { this.auth=auth;this.secure=secure; }
    @PostMapping("/login") public Api.Tokens login(@Valid @RequestBody Api.Login request,HttpServletRequest r,HttpServletResponse s) {
        Api.Tokens result=auth.login(request,r.getRemoteAddr());cookie(s,result.refreshToken(),auth.refreshSeconds());return result;
    }
    @PostMapping("/refresh") public Api.Tokens refresh(@Valid @RequestBody(required=false) Api.Refresh body,
            @CookieValue(name="fitness_refresh",required=false) String cookie,HttpServletResponse s) {
        Api.Tokens result=auth.refresh(body!=null && body.refreshToken()!=null?body.refreshToken():cookie);
        cookie(s,result.refreshToken(),auth.refreshSeconds());return result;
    }
    @PostMapping("/logout") public Map<String,Boolean> logout(@Valid @RequestBody(required=false) Api.Refresh body,
            @CookieValue(name="fitness_refresh",required=false) String cookie,HttpServletResponse s) {
        auth.logout(body!=null && body.refreshToken()!=null?body.refreshToken():cookie);cookie(s,"",0);return Map.of("loggedOut",true);
    }
    @GetMapping("/me") public Api.UserView me() { return Api.user(CurrentUser.get()); }
    @PostMapping("/password") public Map<String,Boolean> password(@Valid @RequestBody Api.PasswordChange request,HttpServletResponse s) {
        auth.changePassword(request);cookie(s,"",0);return Map.of("loginRequired",true);
    }
    private void cookie(HttpServletResponse s,String token,long seconds) {
        s.addHeader(HttpHeaders.SET_COOKIE,ResponseCookie.from("fitness_refresh",token).httpOnly(true).secure(secure)
            .sameSite("Strict").path("/api/auth").maxAge(Duration.ofSeconds(seconds)).build().toString());
        s.setHeader(HttpHeaders.CACHE_CONTROL,"no-store");
    }
}
