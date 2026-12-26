package com.dan.homelense.config;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class Ingress extends OncePerRequestFilter {
    @Value("${homelense.peer}") String peer;
    @Override protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        if (!peer.equals(req.getRemoteAddr()) ||
             ("127.0.0.1".equals(peer) && !java.util.Set.of("localhost","127.0.0.1").contains(req.getServerName())) ||
             (!"GET".equals(req.getMethod()) && !"HEAD".equals(req.getMethod()) &&
              !"1".equals(req.getHeader("X-HomeLense")))) {
            res.setStatus(403);
            return;
        }
        res.setHeader("X-Content-Type-Options","nosniff");
        res.setHeader("Cache-Control","no-store");
        res.setHeader("Referrer-Policy","no-referrer");
        res.setHeader("Content-Security-Policy","default-src 'self'; img-src 'self' data: blob:; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'self'");
        chain.doFilter(req,res);
    }
}
