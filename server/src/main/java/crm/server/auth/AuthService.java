package crm.server.auth;

import crm.common.dto.auth.LoginResponse;
import crm.common.dto.auth.CurrentUserView;
import crm.server.auth.mapper.UserMapper;
import org.springframework.core.env.Environment;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class AuthService {
    private final UserRepository users;
    private final UserSessionRepository sessions;
    private final PasswordEncoder passwords;
    private final JwtTokenService tokens;
    private final CurrentUserProvider currentUserProvider;
    private final UserMapper userMapper;
    private final long expirationSeconds;

    public AuthService(UserRepository users, UserSessionRepository sessions, PasswordEncoder passwords,
                       JwtTokenService tokens, CurrentUserProvider currentUserProvider, UserMapper userMapper, Environment env) {
        this.users = users;
        this.sessions = sessions;
        this.passwords = passwords;
        this.tokens = tokens;
        this.currentUserProvider = currentUserProvider;
        this.userMapper = userMapper;
        this.expirationSeconds = env.getProperty("jwt.expirationSeconds", Long.class, 3600L);

        if (expirationSeconds <= 0) throw new IllegalArgumentException("Срок действия токена должен быть положительным");
    }

    @Transactional(readOnly = true)
    public CurrentUserView currentProfile() {
        return userMapper.toCurrentUserView(currentUserProvider.currentUser());
    }

    @Transactional
    public LoginResponse login(String login, String password) {
        if (login == null || login.isBlank() || password == null || password.isBlank()) throw invalidCredentials();

        User user = users.findByLogin(login).orElseThrow(AuthService::invalidCredentials);
        if (!user.isActive() || !passwords.matches(password, user.getPasswordHash())) throw invalidCredentials();

        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        UserSession session = sessions.saveAndFlush(new UserSession(user, now, now.plusSeconds(expirationSeconds)));
        return new LoginResponse(tokens.issue(session), session.getExpiresAt().toString());
    }

    @Transactional
    public void logout(String sessionClaim) {
        UUID current = currentUserProvider.currentSessionId();
        if (!current.toString().equalsIgnoreCase(sessionClaim))
            throw new AuthenticationCredentialsNotFoundException("Недействительная пользовательская сессия");

        UserSession session = sessions.findById(current)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Недействительная пользовательская сессия"));
        session.revoke(Instant.now());
    }

    private static BadCredentialsException invalidCredentials() {
        return new BadCredentialsException("Неверный логин или пароль");
    }
}
