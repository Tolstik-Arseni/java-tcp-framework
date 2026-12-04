package crm.common.dto.notification;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record NotificationView(UUID id, UUID recipientId, UUID eventId, String type, String message,
                               Instant createdAt, boolean read) { }
