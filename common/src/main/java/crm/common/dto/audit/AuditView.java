package crm.common.dto.audit;

import java.time.Instant;
import java.util.UUID;

public record AuditView(UUID id, UUID actorId, String objectType, UUID objectId, String operation,
                        Instant occurredAt, String attribute, String oldValue, String newValue) { }
