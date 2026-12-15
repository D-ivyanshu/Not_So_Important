package com.example.ratelimiter.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Component
public class RateLimiterFilter extends OncePerRequestFilter {
//    private static final int LIMIT = 10;
//    private static final int WINDOW_SECONDS = 60;
//    private final StringRedisTemplate redis;
//
//    public RateLimiterFilter(StringRedisTemplate redis) {
//        this.redis = redis;
//    }
//    @Override
//    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
//        String ip = request.getRemoteAddr();
//        long currEpoch = (System.currentTimeMillis()/1000);
//        long currWindow = currEpoch/WINDOW_SECONDS;
//        String key = "RL:" + ip + ":" + currWindow;
//        long windowCount= redis.opsForValue().increment(key);
//        if(windowCount == 1) {
//            redis.expire(key, Duration.ofSeconds(WINDOW_SECONDS));
//        }
//        try {
//            Thread.sleep(100);
//        } catch (InterruptedException e) {}
//        long retryAfterSeconds = WINDOW_SECONDS - (currEpoch % WINDOW_SECONDS);
//        if(windowCount > LIMIT) {
//            response.setStatus(429);
//            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
//            response.getWriter().write("Too many requests");
//        } else {
//            filterChain.doFilter(request, response);
//        }
//    }
//}


    private static final int LIMIT = 10;
    private static final long WINDOW_MS = 60_000;
    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> slidingScript;

    public RateLimiterFilter(StringRedisTemplate redis) {
        this.redis = redis;
        this.slidingScript = new DefaultRedisScript<>();
        slidingScript.setScriptSource(
                new ResourceScriptSource(new ClassPathResource("scripts/sliding_window.lua")));
        slidingScript.setResultType(Long.class);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String ip = request.getRemoteAddr();
        long now = System.currentTimeMillis();
        String key = "RL:SW:" + ip;
        String member = now + ":" + UUID.randomUUID();

        Long retryMs = redis.execute(slidingScript, List.of(key),
                String.valueOf(now), String.valueOf(WINDOW_MS),
                String.valueOf(LIMIT), member);

        if (retryMs != null && retryMs > 0) {
            long retryAfterSeconds = (retryMs + 999) / 1000;   // round up to whole seconds
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfterSeconds));
            response.getWriter().write("Too many requests");
        } else {
            filterChain.doFilter(request, response);
        }
    }
}