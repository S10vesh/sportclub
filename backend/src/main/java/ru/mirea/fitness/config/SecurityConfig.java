package ru.mirea.fitness.config;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.*;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import ru.mirea.fitness.error.Errors;
import ru.mirea.fitness.repository.UserRepository;
import ru.mirea.fitness.security.*;
import java.util.*;
@Configuration @EnableMethodSecurity
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }
    @Bean SecurityFilterChain chain(HttpSecurity h,JwtTokens jwt,UserRepository users,ObjectMapper mapper,
            @Value("${app.cors-origins}") String origins) throws Exception {
        List<String> allowed=Arrays.stream(origins.split(",")).map(String::trim).toList();
        CorsConfiguration cors=new CorsConfiguration();
        cors.setAllowedOrigins(allowed); cors.setAllowedMethods(List.of("GET","POST","PUT","DELETE","OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization","Content-Type","X-Correlation-ID"));
        cors.setExposedHeaders(List.of("X-Correlation-ID","Content-Disposition")); cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source=new UrlBasedCorsConfigurationSource();source.registerCorsConfiguration("/**",cors);
        h.cors(c->c.configurationSource(source)).csrf(c->c.disable())
            .sessionManagement(c->c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a->a
                .requestMatchers("/","/index.html","/app.js","/client.js","/styles.css","/favicon.ico","/actuator/health","/error").permitAll()
                .requestMatchers(HttpMethod.POST,"/api/auth/login","/api/auth/refresh","/api/auth/logout","/api/auth/register","/api/auth/register/send-code").permitAll()
                .requestMatchers("/api/auth/**").authenticated()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/client/**").hasRole("CLIENT")
                .requestMatchers("/api/**").hasAnyRole("VIEWER","EDITOR","ADMIN")
                .requestMatchers("/swagger-ui.html","/swagger-ui/**","/v3/api-docs/**").permitAll()
                .anyRequest().authenticated())
            .exceptionHandling(e->e.authenticationEntryPoint((r,s,x)->{
                s.setStatus(401);s.setContentType("application/json");mapper.writeValue(s.getOutputStream(),Errors.body(401,"Требуется вход в систему",r,Map.of()));
            }).accessDeniedHandler((r,s,x)->{
                s.setStatus(403);s.setContentType("application/json");mapper.writeValue(s.getOutputStream(),Errors.body(403,"Недостаточно прав",r,Map.of()));
            }))
            .headers(c->c.addHeaderWriter((r,s)->s.setHeader("Content-Security-Policy",
                "default-src 'self'; script-src 'self'; style-src 'self'"+
                (r.getRequestURI().startsWith("/swagger-ui")?" 'unsafe-inline'":"")+
                "; img-src 'self' data: blob:; connect-src 'self'; frame-ancestors 'none'"))
                .referrerPolicy(r->r.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.SAME_ORIGIN)))
            .addFilterBefore(new JwtFilter(jwt,users,mapper),UsernamePasswordAuthenticationFilter.class);
        return h.build();
    }
}
