package crm.common.dto.lead;

import java.util.List;

public record LeadMatchesView(List<LeadMatchView> leads, List<CustomerMatchView> customers) { }
