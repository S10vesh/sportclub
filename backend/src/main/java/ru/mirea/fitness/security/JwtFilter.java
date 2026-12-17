package ru.mirea.fitness.security;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.JwtException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import ru.mirea.fitness.domain.*;
import ru.mirea.fitness.repository.UserRepository;
import ru.mirea.fitness.error.Errors;
import java.io.IOException;
import java.util.*;
public class JwtFilter extends OncePerRequestFilter {
    private final JwtTokens jwt; private final UserRepository users; private final ObjectMapper mapper;
    public JwtFilter(JwtTokens jwt,UserRepository users,ObjectMapper mapper) { this.jwt=jwt;this.users=users;this.mapper=mapper; }
    @Override protected void doFilterInternal(HttpServletRequest r,HttpServletResponse s,FilterChain c) throws ServletException,IOException {
        String header=r.getHeader("Authorization");
        if(header!=null && header.startsWith("Bearer ")) {
            try {
                var claims=jwt.parse(header.substring(7));
                UserAccount u=users.findById(UUID.fromString(claims.getSubject())).orElse(null);
                Number av=claims.get("av",Number.class);
                if(u!=null && u.active && av!=null && u.authVersion==av.longValue()) {
                    var authorities=u.roles.stream().map(role->new SimpleGrantedAuthority("ROLE_"+role.name())).toList();
                    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(u,null,authorities));
                    if(u.mustChangePassword && r.getRequestURI().startsWith("/api/") &&
                       !Set.of("/api/auth/me","/api/auth/password","/api/auth/logout","/api/auth/refresh").contains(r.getRequestURI())) {
                        s.setStatus(403); s.setContentType("application/json");
                        mapper.writeValue(s.getOutputStream(),Errors.body(403,"Сначала смените временный пароль",r,Map.of())); return;
                    }
                }
            } catch(JwtException | IllegalArgumentException e) { SecurityContextHolder.clearContext(); }
        }
        c.doFilter(r,s);
    }
}
