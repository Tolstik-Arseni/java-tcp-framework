package crm.server.notification;

import crm.server.auth.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification", indexes = @Index(name = "idx_notification_recipient_read", columnList = "recipient_id, is_read"),
        uniqueConstraints = @UniqueConstraint(name = "uq_notification_recipient_event", columnNames = {"recipient_id", "event_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class Notification {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(nullable = false, length = 24)
    private String type;

    @Column(nullable = false, columnDefinition = "text")
    private String message;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    public Notification(User recipient, UUID eventId, String type, String message, Instant createdAt) {
        this.recipient = recipient;
        this.eventId = eventId;
        this.type = type;
        this.message = message;
        this.createdAt = createdAt;
    }

    public void markRead() {
        read = true;
    }
}
