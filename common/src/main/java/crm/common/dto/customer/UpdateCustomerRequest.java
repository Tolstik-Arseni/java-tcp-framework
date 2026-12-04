package crm.common.dto.customer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record UpdateCustomerRequest(@NotBlank @Size(max = 200) String name, @Size(max = 100) String industry,
                                    @Size(max = 253) String domain, @NotNull @PositiveOrZero Long expectedVersion) { }
