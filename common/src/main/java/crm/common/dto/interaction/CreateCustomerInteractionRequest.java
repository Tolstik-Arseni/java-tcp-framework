package crm.common.dto.interaction;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record CreateCustomerInteractionRequest(@NotBlank String type, @NotNull Instant occurredAt,
                                               @NotBlank String description, String result) { }
