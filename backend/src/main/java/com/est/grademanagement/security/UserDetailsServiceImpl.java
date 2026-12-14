package com.est.grademanagement.security;

import com.est.grademanagement.entity.User;
import com.est.grademanagement.enums.Role;
import com.est.grademanagement.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPassword(),
                user.getEnabled(),
                true, true, true,
                user.getRole() == Role.ROLE_HEAD_OF_DEPARTMENT
                        ? List.of(
                            new SimpleGrantedAuthority("ROLE_HEAD_OF_DEPARTMENT"),
                            new SimpleGrantedAuthority("ROLE_TEACHER"))
                        : List.of(new SimpleGrantedAuthority(user.getRole().name()))
        );
    }
}
