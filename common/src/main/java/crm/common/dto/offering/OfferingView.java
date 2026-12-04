package crm.common.dto.offering;

import java.math.BigDecimal;
import java.util.UUID;

public record OfferingView(UUID id, String name, String description, BigDecimal basePrice, boolean active, long version) { }
