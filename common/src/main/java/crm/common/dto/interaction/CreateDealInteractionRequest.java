package crm.common.dto.interaction;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record CreateDealInteractionRequest(@NotBlank String type, @NotBlank String outcome,
                                           @NotNull Instant occurredAt, @NotBlank String description,
                                           String result, Long expectedProposalRevision) {
    public CreateDealInteractionRequest(String type, String outcome, Instant occurredAt, String description, String result) {
        this(type, outcome, occurredAt, description, result, null);
    }
}
