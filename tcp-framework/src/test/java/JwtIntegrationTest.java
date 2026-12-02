import annotations.Endpoint;
import core.Framework;
import enums.RequestMethod;
import integration.security.Auth;
import integration.security.SpringSecurityPlugin;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationProvider;
import protocol.RequestFrame;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtIntegrationTest {
    public static class Controller {
        @Endpoint(method = RequestMethod.GET, pathPattern = "/subject")
        public String subject(@Auth("sub") String subject) { return subject; }
    }

    @Test
    void validatesSignatureExpiryAndClaim() throws Exception {
        SecretKey key = new SecretKeySpec("01234567890123456789012345678901".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        SecretKey otherKey = new SecretKeySpec("abcdefghijklmnopqrstuvwxzy123456".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        var provider = new JwtAuthenticationProvider(decoder);
        try (Framework framework = Framework.builder()
                .plugin(new SpringSecurityPlugin(provider::authenticate)).controller(new Controller()).build()) {
            String valid = token(key, Instant.now().plusSeconds(300));
            String expired = token(key, Instant.now().minusSeconds(300));
            String wrongSignature = token(otherKey, Instant.now().plusSeconds(300));
            assertEquals("user", framework.handle(request(valid)).getBody());
            assertEquals(401, framework.handle(request(expired)).getStatus());
            assertEquals(401, framework.handle(request(wrongSignature)).getStatus());
            assertEquals(401, framework.handle(request("invalid.jwt.token")).getStatus());
            String noSubject = NimbusJwtEncoder.withSecretKey(key).build().encode(JwtEncoderParameters.from(
                    JwsHeader.with(MacAlgorithm.HS256).build(),
                    JwtClaimsSet.builder().issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300)).build()
            )).getTokenValue();
            assertEquals(401, framework.handle(request(noSubject)).getStatus());
            assertEquals(null, org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication());
        }
    }

    private String token(SecretKey key, Instant expiresAt) {
        var encoder = NimbusJwtEncoder.withSecretKey(key).build();
        var claims = JwtClaimsSet.builder().subject("user").issuedAt(Instant.now().minusSeconds(600)).expiresAt(expiresAt).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private RequestFrame request(String token) {
        return new RequestFrame(RequestMethod.GET, "/subject", null, null, token);
    }
}
