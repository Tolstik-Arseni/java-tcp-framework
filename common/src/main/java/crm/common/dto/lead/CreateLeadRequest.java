package crm.common.dto.lead;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;

public record CreateLeadRequest(@NotBlank @Size(max = 200) String organizationName,
                                @NotBlank @Size(max = 160) String contactName,
                                @Size(max = 32) String phone, @Email @Size(max = 254) String email,
                                @NotBlank @Size(max = 32) String source, @NotBlank String need,
                                boolean confirmDespiteMatches) { }
