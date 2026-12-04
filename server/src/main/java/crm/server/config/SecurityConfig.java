package crm.server.config;

import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Configuration
@EnableMethodSecurity(proxyTargetClass = true)
public class SecurityConfig {
    @Bean
    public RSAPublicKey jwtPublicKey(Environment env) throws Exception {
        byte[] bytes = readPem(env.getRequiredProperty("jwt.publicKeyPath"), "PUBLIC KEY");
        return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(bytes));
    }

    @Bean
    public RSAPrivateKey jwtPrivateKey(Environment env) throws Exception {
        byte[] bytes = readPem(env.getRequiredProperty("jwt.privateKeyPath"), "PRIVATE KEY");
        return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(bytes));
    }

    @Bean
    public JwtEncoder jwtEncoder(RSAPublicKey publicKey, RSAPrivateKey privateKey) {
        if (!publicKey.getModulus().equals(privateKey.getModulus()))
            throw new IllegalArgumentException("Открытый и закрытый ключи JWT не составляют пару");

        return NimbusJwtEncoder.withKeyPair(publicKey, privateKey).build();
    }

    @Bean
    public JwtDecoder jwtDecoder(RSAPublicKey publicKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256).build();
        JwtTimestampValidator timestamps = new JwtTimestampValidator(Duration.ZERO);
        timestamps.setAllowEmptyExpiryClaim(false);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamps, this::validateClaims));

        return decoder;
    }

    @Bean
    public AuthenticationManager authenticationManager(JwtDecoder decoder, CurrentUserProvider currentUserProvider) {
        return request -> {
            if (!(request instanceof BearerTokenAuthenticationToken bearer))
                throw new ProviderNotFoundException("Поддерживается только аутентификация по токену");

            Jwt jwt;
            try {
                jwt = decoder.decode(bearer.getToken());
            } catch (JwtException ex) {
                throw new BadCredentialsException("Недействительный токен", ex);
            }

            User user = currentUserProvider.resolveVerifiedToken(jwt);
            var authority = new SimpleGrantedAuthority("ROLE_" + user.getRole().name());
            return new JwtAuthenticationToken(jwt, List.of(authority), jwt.getSubject());
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private OAuth2TokenValidatorResult validateClaims(Jwt jwt) {
        boolean valid = jwt.getIssuedAt() != null && jwt.getExpiresAt() != null
                && !jwt.getIssuedAt().isAfter(Instant.now()) && jwt.getExpiresAt().isAfter(jwt.getIssuedAt())
                && isUuid(jwt.getSubject()) && isUuid(jwt.getId())
                && Set.of("sub", "iat", "exp", "jti").containsAll(jwt.getClaims().keySet());

        return valid ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Некорректные данные токена", null));
    }

    private boolean isUuid(String value) {
        try {
            return UUID.fromString(value).toString().equalsIgnoreCase(value);
        } catch (IllegalArgumentException | NullPointerException ex) {
            return false;
        }
    }

    private byte[] readPem(String path, String label) throws Exception {
        if (path == null || path.isBlank()) throw new IllegalArgumentException("Не указан путь к ключу JWT");

        String pem = Files.readString(Path.of(path));
        String begin = "-----BEGIN " + label + "-----";
        String end = "-----END " + label + "-----";
        if (!pem.contains(begin) || !pem.contains(end)) throw new IllegalArgumentException("Неверный формат ключа JWT");

        return Base64.getMimeDecoder().decode(pem.replace(begin, "").replace(end, ""));
    }
}
