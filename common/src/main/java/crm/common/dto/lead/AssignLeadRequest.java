package crm.common.dto.lead;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

public record AssignLeadRequest(@NotNull UUID managerId, @NotNull @PositiveOrZero Long expectedVersion, String reason) { }
