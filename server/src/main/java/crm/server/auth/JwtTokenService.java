package crm.server.auth;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class JwtTokenService {
    private final JwtEncoder encoder;

    public JwtTokenService(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    public String issue(UserSession session) {
        Instant now = Instant.now();
        if (session.getId() == null || session.getRevokedAt() != null || !session.getExpiresAt().isAfter(now)
                || !session.getUser().isActive())
            throw new IllegalArgumentException("Нельзя выпустить токен для недействительной сессии");

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(session.getUser().getId().toString())
                .id(session.getId().toString())
                .issuedAt(now)
                .expiresAt(session.getExpiresAt())
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
