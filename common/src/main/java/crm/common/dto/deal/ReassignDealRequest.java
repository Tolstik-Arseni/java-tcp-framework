package crm.common.dto.deal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Builder;

import java.util.UUID;

@Builder
public record ReassignDealRequest(@NotNull UUID ownerId, @NotNull @PositiveOrZero Long expectedVersion) { }
