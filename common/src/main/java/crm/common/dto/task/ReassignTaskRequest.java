package crm.common.dto.task;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public record ReassignTaskRequest(@NotNull @PositiveOrZero Long expectedVersion, @NotNull UUID assigneeId,
                                  @NotBlank String reason) { }
