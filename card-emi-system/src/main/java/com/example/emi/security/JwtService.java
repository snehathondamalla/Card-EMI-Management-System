package com.example.emi.security;

import com.example.emi.dto.TokenResponse;
import com.example.emi.entity.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final long expirySeconds;

    public JwtService(JwtEncoder encoder, @Value("${jwt.expiry-minutes:30}") long expiryMinutes) {
        this.encoder = encoder;
        this.expirySeconds = expiryMinutes * 60;
    }

    /** Claims: sub (username), roles, customerId (only for customers), iss, iat, exp. */
    public TokenResponse issue(String username, Role role, Long customerId) {
        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("card-emi-system")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(expirySeconds))
                .subject(username)
                .claim("roles", List.of(role.name()));
        if (customerId != null) {
            claims.claim("customerId", customerId);
        }
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new TokenResponse(token, "Bearer", expirySeconds);
    }
}
