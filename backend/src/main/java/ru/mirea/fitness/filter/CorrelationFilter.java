package ru.mirea.fitness.filter;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.UUID;
@Component @Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationFilter extends OncePerRequestFilter {
    @Override protected void doFilterInternal(HttpServletRequest r,HttpServletResponse s,FilterChain c) throws ServletException,IOException {
        String id=r.getHeader("X-Correlation-ID");
        if(id==null || !id.matches("[A-Za-z0-9_-]{1,64}")) id=UUID.randomUUID().toString();
        r.setAttribute("correlationId",id); s.setHeader("X-Correlation-ID",id); MDC.put("correlationId",id);
        try { c.doFilter(r,s); } finally { MDC.remove("correlationId"); }
    }
}
