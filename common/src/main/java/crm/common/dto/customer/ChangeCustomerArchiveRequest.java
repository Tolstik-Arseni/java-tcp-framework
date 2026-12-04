package crm.common.dto.customer;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ChangeCustomerArchiveRequest(@NotNull @PositiveOrZero Long expectedVersion) { }
