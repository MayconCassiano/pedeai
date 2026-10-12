package com.hamburgueria.web.ratelimit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hamburgueria.web.dto.ErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private static final String GENERIC_LIMIT_MESSAGE = "Muitas tentativas. Aguarde um momento.";

    private final int limit;
    private final long windowMs;
    private final boolean trustForwardedHeaders;
    private final ObjectMapper objectMapper;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public LoginRateLimitFilter(
            @Value("${app.rate-limit.login-attempts}") int limit,
            @Value("${app.rate-limit.login-window-ms}") long windowMs,
            @Value("${app.rate-limit.trust-forwarded-headers}") boolean trustForwardedHeaders,
            ObjectMapper objectMapper) {
        this.limit = limit;
        this.windowMs = windowMs;
        this.trustForwardedHeaders = trustForwardedHeaders;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !isLoginPost(request) && !isInvitePost(request);
    }

    static boolean isLoginPost(HttpServletRequest request) {
        return "POST".equalsIgnoreCase(request.getMethod()) && "/api/auth/login".equals(request.getRequestURI());
    }

    static boolean isInvitePost(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return false;
        }
        String uri = request.getRequestURI();
        return "/api/public/invites/validate".equals(uri) || "/api/public/invites/accept".equals(uri);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        CachedBodyHttpServletRequest cached = request instanceof CachedBodyHttpServletRequest wrapped
                ? wrapped
                : new CachedBodyHttpServletRequest(request);
        String ip = ClientIp.resolve(cached, trustForwardedHeaders);
        String email = extractEmail(cached.getCachedBody());
        long now = Instant.now().toEpochMilli();
        long windowStart = now - windowMs;
        prune(windowStart);

        boolean invite = isInvitePost(cached);
        if (isLimited("ip:" + ip, now, windowStart)
                || (!invite && !email.isEmpty() && isLimited("email:" + email, now, windowStart))) {
            writeLimited(response);
            return;
        }

        record("ip:" + ip, now);
        if (!invite && !email.isEmpty()) {
            record("email:" + email, now);
        }
        filterChain.doFilter(cached, response);
    }

    private boolean isLimited(String key, long now, long windowStart) {
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < windowStart) {
                q.pollFirst();
            }
            return q.size() >= limit;
        }
    }

    private void record(String key, long now) {
        Deque<Long> q = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            q.addLast(now);
        }
    }

    private void prune(long windowStart) {
        hits.forEach((key, q) -> {
            synchronized (q) {
                while (!q.isEmpty() && q.peekFirst() < windowStart) {
                    q.pollFirst();
                }
            }
        });
        hits.entrySet().removeIf(entry -> {
            Deque<Long> q = entry.getValue();
            synchronized (q) {
                return q.isEmpty();
            }
        });
    }

    private String extractEmail(byte[] body) {
        if (body == null || body.length == 0) {
            return "";
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            JsonNode email = node.get("email");
            if (email == null || email.isNull()) {
                return "";
            }
            return email.asText("").trim().toLowerCase();
        } catch (Exception ignored) {
            return "";
        }
    }

    public void clear() {
        hits.clear();
    }

    private void writeLimited(HttpServletResponse response) throws IOException {
        response.setStatus(429);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), new ErrorResponse(GENERIC_LIMIT_MESSAGE));
    }
}
