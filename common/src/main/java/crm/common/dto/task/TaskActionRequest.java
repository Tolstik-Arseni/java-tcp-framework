package crm.common.dto.task;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;

public record TaskActionRequest(@NotNull @PositiveOrZero Long expectedVersion, String text, Instant dueAt) { }
