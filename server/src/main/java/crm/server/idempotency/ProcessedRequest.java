package crm.server.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processed_request")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProcessedRequest {
    @Id @Column(name = "request_id")
    private UUID requestId;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(nullable = false, length = 100)
    private String command;
    @Column(name = "request_hash", nullable = false, length = 128)
    private String requestHash;
    @Column(columnDefinition = "text")
    private String response;
    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;
}
