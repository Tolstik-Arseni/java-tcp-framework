package crm.common.dto.deal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.time.LocalDate;
import java.util.UUID;

@Builder
public record UpdateDealDetailsRequest(@NotBlank @Size(max = 200) String title, UUID contactId,
                                       LocalDate plannedClose, @NotNull @PositiveOrZero Long expectedVersion) { }
