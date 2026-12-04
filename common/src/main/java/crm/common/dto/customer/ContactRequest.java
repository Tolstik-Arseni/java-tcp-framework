package crm.common.dto.customer;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;

public record ContactRequest(@NotBlank @Size(max = 160) String fullName, @Size(max = 32) String phone,
                             @Email @Size(max = 254) String email, @Size(max = 160) String position,
                             boolean primary, Long expectedVersion) { }
