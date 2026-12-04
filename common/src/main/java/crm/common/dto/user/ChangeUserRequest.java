package crm.common.dto.user;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ChangeUserRequest(@NotNull @PositiveOrZero Long expectedVersion, String role, Boolean active) { }
