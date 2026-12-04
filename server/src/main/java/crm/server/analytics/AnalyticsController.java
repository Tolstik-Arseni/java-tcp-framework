package crm.server.analytics;

import annotations.Endpoint;
import annotations.RequestParam;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.analytics.SalesAnalyticsView;
import enums.RequestMethod;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import java.time.Instant;

@TcpController
@Component
@RoutePrefix(pathPattern = "/analytics")
@PreAuthorize("isAuthenticated()")
public class AnalyticsController {
    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) { this.service = service; }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/sales")
    public SalesAnalyticsView sales(@RequestParam(name = "from") String from, @RequestParam(name = "to") String to) {
        try {
            return service.sales(Instant.parse(from), Instant.parse(to));
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Даты периода должны быть указаны в формате ISO-8601", e);
        }
    }
}
