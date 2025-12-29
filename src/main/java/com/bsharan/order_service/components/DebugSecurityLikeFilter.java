package com.bsharan.order_service.components;

import java.io.IOException;
import java.util.Collections;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class DebugSecurityLikeFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        log.info("Incoming request: method={}, uri={}, headers={}",
                request.getMethod(),
                request.getRequestURI(),
                Collections.list(request.getHeaderNames()));

        filterChain.doFilter(request, response);

        log.info("Outgoing response: status={}", response.getStatus());
    }
}
