package crm.server.analytics;

import crm.common.dto.analytics.SalesAnalyticsView;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.deal.DealRepository;
import crm.server.deal.DealStage;
import crm.server.lead.LeadRepository;
import crm.server.task.TaskRepository;
import crm.server.task.TaskStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AnalyticsService {
    private final DealRepository deals;
    private final LeadRepository leads;
    private final TaskRepository tasks;
    private final CurrentUserProvider currentUserProvider;

    public AnalyticsService(DealRepository deals, LeadRepository leads, TaskRepository tasks, CurrentUserProvider currentUserProvider) {
        this.deals = deals;
        this.leads = leads;
        this.tasks = tasks;
        this.currentUserProvider = currentUserProvider;
    }

    @Transactional(readOnly = true)
    public SalesAnalyticsView sales(Instant from, Instant to) {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.TEAM_LEAD && actor.getRole() != UserRole.MANAGER)
            throw new AccessDeniedException("Недостаточно прав для просмотра аналитики");
        if (from == null || to == null || !from.isBefore(to))
            throw new IllegalArgumentException("Укажите корректные границы периода");
        boolean all = actor.getRole() == UserRole.ADMIN || actor.getRole() == UserRole.TEAM_LEAD;

        Map<String, Long> stages = new LinkedHashMap<>();
        for (DealStage stage : DealStage.values()) stages.put(stage.name(), 0L);
        for (Object[] row : deals.countByStageForAnalytics(all, actor.getId()))
            stages.put(((DealStage) row[0]).name(), ((Number) row[1]).longValue());

        long won = 0;
        long lost = 0;
        BigDecimal amount = BigDecimal.ZERO;
        for (Object[] row : deals.closedForAnalytics(all, actor.getId(), from, to)) {
            if (row[0] == DealStage.WON) {
                won = ((Number) row[1]).longValue();
                amount = (BigDecimal) row[2];
            } else if (row[0] == DealStage.LOST) lost = ((Number) row[1]).longValue();
        }

        long registered = leads.countRegistered(all, actor.getId(), from, to);
        long converted = leads.countConverted(all, actor.getId(), from, to);
        Number average = deals.averageClosedDurationSeconds(all, actor.getId(), from, to);
        Map<String, Long> reasons = new LinkedHashMap<>();
        for (Object[] row : deals.lossReasonsForAnalytics(all, actor.getId(), from, to))
            reasons.put((String) row[0], ((Number) row[1]).longValue());
        long overdue = tasks.countOverdue(all, actor.getId(), List.of(TaskStatus.NEW, TaskStatus.IN_PROGRESS), Instant.now());

        return new SalesAnalyticsView(stages, won, lost, amount, percent(won, won + lost), registered, converted,
                percent(converted, registered), average == null ? null : new BigDecimal(average.toString()), overdue, reasons);
    }

    private BigDecimal percent(long numerator, long denominator) {
        if (denominator == 0) return null;
        return BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }
}
