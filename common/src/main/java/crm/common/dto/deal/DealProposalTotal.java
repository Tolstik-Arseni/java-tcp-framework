package crm.common.dto.deal;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record DealProposalTotal(BigDecimal amount) { }
