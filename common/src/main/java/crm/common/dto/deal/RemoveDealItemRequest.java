package crm.common.dto.deal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Builder;

@Builder
public record RemoveDealItemRequest(@NotNull @PositiveOrZero Long expectedVersion, String proposalChangeReason) { }
