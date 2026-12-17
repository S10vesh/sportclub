package ru.mirea.fitness.security;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.mirea.fitness.domain.UserAccount;
import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.*;
@Component
public class JwtTokens {
    private final SecretKey key;
    private final String issuer;
    public final long accessSeconds;
    public JwtTokens(@Value("${app.jwt.secret-base64}") String secret,@Value("${app.jwt.issuer}") String issuer,
            @Value("${app.jwt.access-minutes}") long minutes) {
        byte[] bytes=Base64.getDecoder().decode(secret);
        if(bytes.length<32 || minutes<1 || minutes>60) throw new IllegalArgumentException("JWT requires >= 256 bits and 1..60 minutes lifetime");
        key=Keys.hmacShaKeyFor(bytes); this.issuer=issuer; accessSeconds=minutes*60;
    }
    public String issue(UserAccount u) {
        Instant now=Instant.now();
        return Jwts.builder().issuer(issuer).subject(u.id.toString()).claim("av",u.authVersion)
                .issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(accessSeconds)))
                .id(UUID.randomUUID().toString()).signWith(key).compact();
    }
    public Claims parse(String token) { return Jwts.parser().verifyWith(key).requireIssuer(issuer).build().parseSignedClaims(token).getPayload(); }
}
