package crm.common.dto.customer;

import java.util.UUID;

public record ContactView(UUID id, UUID customerId, String fullName, String phone, String email,
                          String position, boolean primary, long version) { }
