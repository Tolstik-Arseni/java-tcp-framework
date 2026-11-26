package crm.common.dto.deal;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.UUID;

@Builder
public record DealItemView(int positionNo, UUID serviceId, String serviceName, BigDecimal quantity,
                           BigDecimal agreedPrice, BigDecimal amount, long version) { }
