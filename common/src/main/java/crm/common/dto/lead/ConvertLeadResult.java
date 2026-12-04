package crm.common.dto.lead;

import lombok.Builder;

import java.util.UUID;

@Builder
public record ConvertLeadResult(UUID leadId, UUID customerId, UUID contactId, UUID dealId) { }
