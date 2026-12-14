package com.est.grademanagement.service;

import io.jsonwebtoken.JwtException;
import com.est.grademanagement.dto.request.ChangePasswordRequest;
import com.est.grademanagement.dto.request.LoginRequest;
import com.est.grademanagement.dto.request.RefreshTokenRequest;
import com.est.grademanagement.dto.response.AuthResponse;
import com.est.grademanagement.entity.User;
import com.est.grademanagement.exception.BusinessException;
import com.est.grademanagement.repository.UserRepository;
import com.est.grademanagement.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;

    public AuthResponse login(LoginRequest request) {
        String identifier = request.getUsername().strip();
        User account = userRepository.findByUsername(identifier)
                .or(() -> userRepository.findByEmail(identifier))
                .orElse(null);
        String username = account == null ? identifier : account.getUsername();
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, request.getPassword()));

        if (account == null) {
            throw new BadCredentialsException("Invalid credentials");
        }

        UserDetails userDetails = userDetailsService.loadUserByUsername(account.getUsername());
        String accessToken = jwtService.generateToken(userDetails);
        String refreshToken = jwtService.generateRefreshToken(userDetails);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .username(account.getUsername())
                .email(account.getEmail())
                .role(account.getRole())
                .build();
    }

    public AuthResponse refresh(RefreshTokenRequest request) {
        final String username;
        final UserDetails userDetails;
        try {
            username = jwtService.extractUsername(request.getRefreshToken());
            userDetails = userDetailsService.loadUserByUsername(username);
        } catch (JwtException | IllegalArgumentException | UsernameNotFoundException ex) {
            throw new BadCredentialsException("Invalid refresh token");
        }
        if (!userDetails.isEnabled()) {
            throw new BadCredentialsException("Invalid refresh token");
        }
        String newAccessToken = jwtService.generateToken(userDetails);
        String newRefreshToken = jwtService.generateRefreshToken(userDetails);
        User user = userRepository.findByUsername(username).orElseThrow();
        return AuthResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .username(user.getUsername())
                .email(user.getEmail())
                .role(user.getRole())
                .build();
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("User not found"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BusinessException("Current password is incorrect");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }
}
