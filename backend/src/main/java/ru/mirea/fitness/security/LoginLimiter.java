package ru.mirea.fitness.security;
import org.springframework.stereotype.Component;
import ru.mirea.fitness.error.ApiException;
import org.springframework.http.HttpStatus;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
/** IP buckets supplement the persistent per-account lock and also cover unknown logins. */
@Component
public class LoginLimiter {
    private record Window(long start,int count) {}
    private final ConcurrentHashMap<String,Window> attempts=new ConcurrentHashMap<>();
    public void check(String ip) {
        long now=Instant.now().getEpochSecond();
        if(attempts.size()>10000) attempts.entrySet().removeIf(e->e.getValue().start<now-900);
        if(attempts.size()>10000 && !attempts.containsKey(ip)) throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"Повторите вход позже");
        Window w=attempts.compute(ip,(k,v)->v==null || v.start<now-900?new Window(now,1):new Window(v.start,v.count+1));
        if(w.count>30) throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,"Слишком много попыток входа. Повторите через 15 минут");
    }
}
