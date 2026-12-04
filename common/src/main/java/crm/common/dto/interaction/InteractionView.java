package crm.common.dto.interaction;

import lombok.Builder;

import java.time.Instant;
import java.util.UUID;

@Builder
public record InteractionView(UUID id, UUID authorId, UUID leadId, UUID customerId, UUID dealId, String type, String outcome,
                              Instant occurredAt, String description, String result, long version, Long proposalRevision) { }
