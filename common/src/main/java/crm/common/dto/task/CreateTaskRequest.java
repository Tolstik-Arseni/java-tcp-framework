package crm.common.dto.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public record CreateTaskRequest(@NotNull UUID assigneeId, UUID leadId, UUID customerId, UUID dealId,
                                @NotBlank @Size(max = 200) String title, @NotNull Instant dueAt,
                                @NotBlank @Size(max = 24) String priority) { }
