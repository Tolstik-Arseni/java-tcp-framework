package crm.server.persistence;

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
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.Getter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_log", indexes = {
        @Index(name = "idx_audit_object", columnList = "object_type, object_id"),
        @Index(name = "idx_audit_actor", columnList = "actor_id")
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class AuditLog {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(name = "object_type", nullable = false, length = 40)
    private String objectType;

    @Column(name = "object_id", nullable = false)
    private UUID objectId;

    @Column(nullable = false, length = 32)
    private String operation;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(length = 100)
    private String attribute;

    @Column(name = "old_value", columnDefinition = "text")
    private String oldValue;

    @Column(name = "new_value", columnDefinition = "text")
    private String newValue;

    public AuditLog(User actor, String objectType, UUID objectId, String operation, Instant occurredAt,
                    String attribute, String oldValue, String newValue) {
        this.actor = actor;
        this.objectType = objectType;
        this.objectId = objectId;
        this.operation = operation;
        this.occurredAt = occurredAt;
        this.attribute = attribute;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }
}
