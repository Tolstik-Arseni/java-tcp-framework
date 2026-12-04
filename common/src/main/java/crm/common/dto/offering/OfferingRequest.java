package crm.common.dto.offering;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record OfferingRequest(@NotBlank @Size(max = 200) String name, String description,
                              @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal basePrice,
                              boolean active, Long expectedVersion) { }
