package com.example.smartfridge.security;

import com.example.smartfridge.controllers.ApiPaths;
import com.example.smartfridge.exceptions.RateLimitExceededException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/** Limits how often one client address may call the credential endpoints. */
@Component
@RequiredArgsConstructor
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuthRateLimitFilter.class);
    private static final Set<String> LIMITED_PATHS = Set.of(
            ApiPaths.AUTH + "/login", ApiPaths.AUTH + "/register", ApiPaths.AUTH + "/refresh");

    private final RateLimiter rateLimiter;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !LIMITED_PATHS.contains(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            rateLimiter.check(request.getRemoteAddr() + " " + request.getRequestURI());
        } catch (RateLimitExceededException e) {
            LOGGER.warn("Rate limit exceeded: path={}, remoteAddr={}", request.getRequestURI(),
                    request.getRemoteAddr());
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(e.getRetryAfterSeconds()));
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("""
                    {"status":429,"title":"Too Many Requests","detail":"Too many attempts. Try again later"}
                    """);
            return;
        }
        chain.doFilter(request, response);
    }
}
