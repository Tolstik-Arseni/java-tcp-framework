package crm.common.dto.deal;

import lombok.Builder;

import java.time.LocalDate;
import java.util.UUID;

@Builder
public record DealSummary(UUID id, UUID customerId, String title, String stage, LocalDate plannedClose, long version) { }
