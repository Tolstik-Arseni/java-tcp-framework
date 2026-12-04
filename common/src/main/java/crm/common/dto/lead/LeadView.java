package crm.common.dto.lead;

import java.time.Instant;
import java.util.UUID;

public record LeadView(UUID id, UUID ownerId, String organizationName, String contactName,
                       String phone, String email, String source, String need, String status,
                       Instant createdAt, UUID convertedCustomerId, UUID convertedDealId, long version) { }
