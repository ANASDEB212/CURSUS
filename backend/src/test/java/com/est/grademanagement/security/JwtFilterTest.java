package com.est.grademanagement.security;

import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class JwtFilterTest {

    private final JwtService jwtService = mock(JwtService.class);
    private final UserDetailsService users = mock(UserDetailsService.class);
    private final JwtFilter filter = new JwtFilter(jwtService, users);

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anExpiredTokenReachesTheSecurityChainUnauthenticated() throws Exception {
        when(jwtService.extractUsername("expired")).thenThrow(mock(ExpiredJwtException.class));
        MockHttpServletRequest request = requestWithToken("expired");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertSame(request, chain.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(users);
    }

    @Test
    void aDisabledAccountCannotAuthenticateWithAnExistingToken() throws Exception {
        when(jwtService.extractUsername("access")).thenReturn("student");
        when(users.loadUserByUsername("student")).thenReturn(
                User.withUsername("student").password("unused").roles("STUDENT").disabled(true).build());

        filter.doFilter(requestWithToken("access"), new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void aValidBearerTokenAuthenticatesTheNotificationStream() throws Exception {
        when(jwtService.extractUsername("access")).thenReturn("student");
        when(users.loadUserByUsername("student")).thenReturn(
                User.withUsername("student").password("unused").roles("STUDENT").build());

        filter.doFilter(requestWithToken("access"), new MockHttpServletResponse(), new MockFilterChain());

        assertEquals("student", SecurityContextHolder.getContext().getAuthentication().getName());
    }

    private MockHttpServletRequest requestWithToken(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/notifications/stream");
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }
}
