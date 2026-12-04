package crm.server.auth;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Component
public class CurrentUserProvider {
    private final UserSessionRepository sessions;

    public CurrentUserProvider(UserSessionRepository sessions) {
        this.sessions = sessions;
    }

    @Transactional(readOnly = true)
    public User resolveVerifiedToken(Jwt jwt) {
        return findCurrentUser(jwt);
    }

    @Transactional(readOnly = true)
    public User currentUser() {
        return findCurrentUser(authenticatedJwt());
    }

    @Transactional(readOnly = true)
    public User requireUser(UUID expectedId) {
        User user = findCurrentUser(authenticatedJwt());
        if (!user.getId().equals(expectedId)) throw denied();

        return user;
    }

    @Transactional(readOnly = true)
    public UUID currentSessionId() {
        Jwt jwt = authenticatedJwt();
        findCurrentUser(jwt);
        return parseUuid(jwt.getId());
    }

    private Jwt authenticatedJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || !(authentication.getPrincipal() instanceof Jwt jwt))
            throw denied();
        return jwt;
    }

    private User findCurrentUser(Jwt jwt) {
        if (jwt == null || jwt.getExpiresAt() == null || !jwt.getExpiresAt().isAfter(Instant.now())) throw denied();

        UUID userId = parseUuid(jwt.getSubject());
        UUID sessionId = parseUuid(jwt.getId());
        UserSession session = sessions.findById(sessionId).orElseThrow(CurrentUserProvider::denied);

        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(Instant.now())) throw denied();

        User user = session.getUser();
        if (user == null || !user.isActive() || !userId.equals(user.getId())) throw denied();

        return user;
    }

    private UUID parseUuid(String value) {
        try {
            UUID id = UUID.fromString(value);
            if (!id.toString().equalsIgnoreCase(value)) throw denied();
            return id;
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw denied();
        }
    }

    private static AuthenticationCredentialsNotFoundException denied() {
        return new AuthenticationCredentialsNotFoundException("Недействительная пользовательская сессия");
    }
}
