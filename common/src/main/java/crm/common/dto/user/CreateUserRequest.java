package crm.common.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(@NotBlank @Size(max = 64) String login, @NotBlank String password,
                                @NotBlank @Size(max = 160) String fullName, @NotBlank String role) { }
