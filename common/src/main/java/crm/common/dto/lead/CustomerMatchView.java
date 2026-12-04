package crm.common.dto.lead;

import lombok.Builder;

import java.util.UUID;

@Builder
public record CustomerMatchView(UUID id, String name, String domain, boolean archived) { }
