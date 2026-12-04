package crm.server.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "user_session", indexes = @Index(name = "idx_user_session_user", columnList = "user_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSession {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public UserSession(User user, Instant createdAt, Instant expiresAt) {
        this.user = Objects.requireNonNull(user, "Пользователь обязателен");
        this.createdAt = Objects.requireNonNull(createdAt, "Время создания обязательно");
        this.expiresAt = Objects.requireNonNull(expiresAt, "Время окончания обязательно");

        if (!expiresAt.isAfter(createdAt))
            throw new IllegalArgumentException("Время окончания сессии должно быть позже времени создания");
    }

    public void revoke(Instant now) {
        Objects.requireNonNull(now, "Время отзыва обязательно");
        if (revokedAt == null) revokedAt = now;
    }
}
