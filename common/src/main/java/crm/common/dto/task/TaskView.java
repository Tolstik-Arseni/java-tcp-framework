package crm.common.dto.task;

import java.time.Instant;
import java.util.UUID;

public record TaskView(UUID id, UUID authorId, UUID assigneeId, UUID leadId, UUID customerId, UUID dealId,
                       String title, Instant dueAt, String priority, String status, String result,
                       String cancelReason, long version) { }
