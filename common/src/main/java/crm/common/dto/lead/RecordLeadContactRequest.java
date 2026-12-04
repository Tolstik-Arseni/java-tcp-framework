package crm.common.dto.lead;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;

public record RecordLeadContactRequest(@NotBlank String type, @NotNull Instant occurredAt, @NotBlank String description,
                                       String result, boolean contactEstablished,
                                       @NotNull @PositiveOrZero Long expectedVersion) { }
