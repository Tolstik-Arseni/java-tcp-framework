package crm.common.dto.lead;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Builder;

import java.util.UUID;

@Builder
public record ConvertLeadRequest(UUID customerId, UUID contactId, boolean confirmNewCustomerDespiteMatches,
                                 @NotBlank @Size(max = 200) String dealTitle,
                                 @NotNull @PositiveOrZero Long expectedVersion) { }
