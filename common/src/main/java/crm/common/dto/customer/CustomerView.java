package crm.common.dto.customer;

import java.util.UUID;

public record CustomerView(UUID id, UUID ownerId, String name, String industry,
                           String domain, boolean archived, long version) { }
