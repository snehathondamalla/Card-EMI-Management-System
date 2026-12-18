package com.example.emi.security;

import com.example.emi.dto.TokenResponse;
import com.example.emi.entity.Role;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    JwtService service;
    JwtDecoder decoder;

    @BeforeEach
    void setUp() {
        SecretKey key = new SecretKeySpec(
                "test-secret-test-secret-test-secret-12".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        service = new JwtService(encoder, 30);
    }

    @Test
    void tokenCarriesSubjectRoleAndCustomerId() {
        TokenResponse token = service.issue("customer1", Role.CUSTOMER, 7L);

        Jwt jwt = decoder.decode(token.accessToken());
        assertEquals("customer1", jwt.getSubject());
        assertEquals(List.of("CUSTOMER"), jwt.getClaimAsStringList("roles"));
        assertEquals(7L, ((Number) jwt.getClaim("customerId")).longValue());
        assertTrue(jwt.getExpiresAt().isAfter(Instant.now()));
        assertEquals("Bearer", token.tokenType());
        assertEquals(1800, token.expiresInSeconds());
    }

    @Test
    void adminTokenHasNoCustomerId() {
        Jwt jwt = decoder.decode(service.issue("admin", Role.ADMIN, null).accessToken());
        assertEquals(List.of("ADMIN"), jwt.getClaimAsStringList("roles"));
        assertNull(jwt.getClaim("customerId"));
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = service.issue("customer1", Role.CUSTOMER, 7L).accessToken();
        assertThrows(JwtException.class, () -> decoder.decode(token + "x"));
    }
}
