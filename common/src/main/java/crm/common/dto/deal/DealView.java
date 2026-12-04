package crm.common.dto.deal;

import lombok.Builder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Builder
public record DealView(UUID id, UUID customerId, UUID ownerId, UUID leadId, UUID contactId,
                       String title, String stage, LocalDate plannedClose, Instant closedAt,
                       BigDecimal finalAmount, String lossReason, long version, long proposalRevision,
                       BigDecimal proposalAmount, List<DealItemView> items) { }
