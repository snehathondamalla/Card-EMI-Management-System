package com.example.emi.security;

import com.example.emi.dto.LoginRequest;
import com.example.emi.dto.TokenResponse;
import com.example.emi.entity.AppUser;
import com.example.emi.repository.AppUserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final AppUserRepository userRepository;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager,
                       AppUserRepository userRepository, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.userRepository = userRepository;
        this.jwtService = jwtService;
    }

    /**
     * AuthenticationManager -> DaoAuthenticationProvider -> UserDetailsService + BCrypt check.
     * A wrong password throws BadCredentialsException, which the exception handler turns into 401.
     */
    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        AppUser user = userRepository.findByUsername(request.username()).orElseThrow();
        Long customerId = user.getCustomer() != null ? user.getCustomer().getId() : null;
        return jwtService.issue(user.getUsername(), user.getRole(), customerId);
    }
}
