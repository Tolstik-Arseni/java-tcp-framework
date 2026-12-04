package crm.common.dto.lead;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ChangeLeadStatusRequest(@NotBlank String status, @NotNull @PositiveOrZero Long expectedVersion,
                                      String reason, boolean needConfirmed, boolean interestConfirmed) { }
