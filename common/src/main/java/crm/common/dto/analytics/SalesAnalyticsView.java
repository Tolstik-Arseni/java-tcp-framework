package crm.common.dto.analytics;

import java.math.BigDecimal;
import java.util.Map;

public record SalesAnalyticsView(Map<String, Long> stages, long won, long lost, BigDecimal wonAmount,
                                 BigDecimal wonPercent, long leads, long convertedLeads,
                                 BigDecimal leadConversionPercent, BigDecimal averageCycleSeconds,
                                 long overdueTasks, Map<String, Long> lossReasons) { }
