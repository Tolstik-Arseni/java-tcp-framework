package crm.server.auth;

import annotations.Endpoint;
import annotations.TcpController;
import config.FrameworkBuilder;
import core.Framework;
import enums.RequestMethod;
import integration.security.Auth;
import integration.security.SpringSecurityPlugin;
import integration.spring.SpringPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import protocol.RequestFrame;
import crm.server.config.SecurityConfig;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityIntegrationTest {
    private KeyPair keys;
    private UserSessionRepository sessions;
    private UserSession session;
    private User user;
    private UUID userId;
    private UUID sessionId;
    private AuthenticationManager manager;

    @BeforeEach
    void setUp() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
        userId = UUID.randomUUID();
        sessionId = UUID.randomUUID();
        user = mock(User.class);
        session = mock(UserSession.class);
        sessions = mock(UserSessionRepository.class);
        when(user.getId()).thenReturn(userId);
        when(user.isActive()).thenReturn(true);
        when(user.getRole()).thenReturn(UserRole.MANAGER);
        when(session.getUser()).thenReturn(user);
        when(session.getExpiresAt()).thenReturn(Instant.now().plusSeconds(600));
        when(sessions.findById(sessionId)).thenReturn(Optional.of(session));

        SecurityConfig config = new SecurityConfig();
        manager = config.authenticationManager(config.jwtDecoder((RSAPublicKey) keys.getPublic()), new CurrentUserProvider(sessions));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesWithCurrentDatabaseRole() {
        String token = token(userId.toString(), sessionId.toString(), Instant.now().plusSeconds(300));
        var first = manager.authenticate(new BearerTokenAuthenticationToken(token));
        assertTrue(first.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_MANAGER")));

        when(user.getRole()).thenReturn(UserRole.TEAM_LEAD);
        var second = manager.authenticate(new BearerTokenAuthenticationToken(token));
        assertTrue(second.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TEAM_LEAD")));
        assertTrue(second.getPrincipal() instanceof org.springframework.security.oauth2.jwt.Jwt);
        SecurityContextHolder.getContext().setAuthentication(second);
        assertEquals(user, new CurrentUserProvider(sessions).requireUser(userId));
        assertThrows(org.springframework.security.core.AuthenticationException.class,
                () -> new CurrentUserProvider(sessions).requireUser(UUID.randomUUID()));
    }

    @Test
    void rejectsExpiredMalformedClaimsAndOtherSignatures() throws Exception {
        assertRejected(token(userId.toString(), sessionId.toString(), Instant.now().minusSeconds(1)));
        assertRejected(token("not-uuid", sessionId.toString(), Instant.now().plusSeconds(300)));
        assertRejected(token(userId.toString(), "not-uuid", Instant.now().plusSeconds(300)));
        assertRejected(token(userId.toString(), null, Instant.now().plusSeconds(300)));
        assertRejected(token(null, sessionId.toString(), Instant.now().plusSeconds(300)));
        assertRejected(encode(keys, JwtClaimsSet.builder().subject(userId.toString()).id(sessionId.toString())
                .expiresAt(Instant.now().plusSeconds(300)).build()));
        assertRejected(encode(keys, JwtClaimsSet.builder().subject(userId.toString()).id(sessionId.toString())
                .issuedAt(Instant.now().minusSeconds(1)).build()));
        assertRejected(tokenWithExtraRole());

        var secret = new SecretKeySpec("01234567890123456789012345678901".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var macEncoder = NimbusJwtEncoder.withSecretKey(secret).build();
        String wrongAlgorithm = macEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                claims(userId.toString(), sessionId.toString(), Instant.now().plusSeconds(300)))).getTokenValue();
        assertRejected(wrongAlgorithm);

        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair other = generator.generateKeyPair();
        String wrong = encode(other, claims(userId.toString(), sessionId.toString(), Instant.now().plusSeconds(300)));
        assertRejected(wrong);
    }

    @Test
    void issuesOnlyApprovedClaimsWithSessionAsJti() {
        when(session.getId()).thenReturn(sessionId);
        var encoder = NimbusJwtEncoder.withKeyPair((RSAPublicKey) keys.getPublic(), (RSAPrivateKey) keys.getPrivate()).build();
        String token = new JwtTokenService(encoder).issue(session);

        var jwt = new SecurityConfig().jwtDecoder((RSAPublicKey) keys.getPublic()).decode(token);
        assertEquals(userId.toString(), jwt.getSubject());
        assertEquals(sessionId.toString(), jwt.getId());
        assertEquals(java.util.Set.of("sub", "iat", "exp", "jti"), jwt.getClaims().keySet());
        assertEquals("RS256", jwt.getHeaders().get("alg"));
    }

    @Test
    void rejectsMissingMismatchedRevokedExpiredAndBlockedSessions() {
        String token = token(userId.toString(), sessionId.toString(), Instant.now().plusSeconds(300));

        when(sessions.findById(sessionId)).thenReturn(Optional.empty());
        assertRejected(token);
        when(sessions.findById(sessionId)).thenReturn(Optional.of(session));
        when(user.getId()).thenReturn(UUID.randomUUID());
        assertRejected(token);
        when(user.getId()).thenReturn(userId);
        when(session.getRevokedAt()).thenReturn(Instant.now());
        assertRejected(token);
        when(session.getRevokedAt()).thenReturn(null);
        when(session.getExpiresAt()).thenReturn(Instant.now().minusSeconds(1));
        assertRejected(token);
        when(session.getExpiresAt()).thenReturn(Instant.now().plusSeconds(300));
        when(user.isActive()).thenReturn(false);
        assertRejected(token);
    }

    @TcpController
    public static class ClaimsController {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/claims")
        @PreAuthorize("hasRole('MANAGER')")
        public String claims(@Auth("sub") String subject, @Auth("jti") String id) {
            return subject + ":" + id;
        }
    }

    @Configuration
    @EnableMethodSecurity(proxyTargetClass = true)
    static class TestConfig {
        @Bean ClaimsController claimsController() { return new ClaimsController(); }
    }

    @Test
    void frameworkUsesVerifiedClaimsMethodSecurityAndClearsContext() throws Exception {
        String token = token(userId.toString(), sessionId.toString(), Instant.now().plusSeconds(300));
        try (var context = new AnnotationConfigApplicationContext(TestConfig.class);
             Framework framework = new FrameworkBuilder().plugin(new SpringPlugin(context))
                     .plugin(new SpringSecurityPlugin(manager)).build()) {
            assertEquals(401, framework.handle(request(null)).getStatus());
            assertEquals(userId + ":" + sessionId, framework.handle(request(token)).getBody());
            assertNull(SecurityContextHolder.getContext().getAuthentication());

            when(user.getRole()).thenReturn(UserRole.EXECUTOR);
            assertEquals(403, framework.handle(request(token)).getStatus());
            assertNull(SecurityContextHolder.getContext().getAuthentication());
        }
    }

    private RequestFrame request(String token) {
        return new RequestFrame(RequestMethod.GET, "/claims", null, token);
    }

    private void assertRejected(String token) {
        assertThrows(org.springframework.security.core.AuthenticationException.class,
                () -> manager.authenticate(new BearerTokenAuthenticationToken(token)));
    }

    private String token(String subject, String id, Instant expiry) {
        return encode(keys, claims(subject, id, expiry));
    }

    private JwtClaimsSet claims(String subject, String id, Instant expiry) {
        var builder = JwtClaimsSet.builder().issuedAt(Instant.now().minusSeconds(60)).expiresAt(expiry);
        if (subject != null) builder.subject(subject);
        if (id != null) builder.id(id);
        return builder.build();
    }

    private String tokenWithExtraRole() {
        var claims = JwtClaimsSet.builder().subject(userId.toString()).id(sessionId.toString())
                .issuedAt(Instant.now().minusSeconds(1)).expiresAt(Instant.now().plusSeconds(300))
                .claim("role", "ADMIN").build();
        return encode(keys, claims);
    }

    private String encode(KeyPair keyPair, JwtClaimsSet claims) {
        var encoder = NimbusJwtEncoder.withKeyPair((RSAPublicKey) keyPair.getPublic(), (RSAPrivateKey) keyPair.getPrivate()).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
    }
}
