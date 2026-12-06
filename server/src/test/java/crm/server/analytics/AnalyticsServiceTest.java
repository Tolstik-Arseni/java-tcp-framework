package crm.server.analytics;

import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.deal.DealRepository;
import crm.server.deal.DealStage;
import crm.server.lead.LeadRepository;
import crm.server.task.TaskRepository;
import crm.server.task.TaskStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AnalyticsServiceTest {
    private final DealRepository deals = mock(DealRepository.class);
    private final LeadRepository leads = mock(LeadRepository.class);
    private final TaskRepository tasks = mock(TaskRepository.class);
    private final CurrentUserProvider users = mock(CurrentUserProvider.class);
    private final AnalyticsService service = new AnalyticsService(deals, leads, tasks, users);
    private final Instant from = Instant.parse("2026-01-01T00:00:00Z");
    private final Instant to = Instant.parse("2027-01-01T00:00:00Z");

    private void manager() {
        User user = mock(User.class);
        when(user.getRole()).thenReturn(UserRole.MANAGER);
        when(user.getId()).thenReturn(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        when(users.currentUser()).thenReturn(user);
    }

    @Test
    void calculatesSuccessRateForThreeWonAndTwoLost() {
        manager();
        when(deals.closedForAnalytics(anyBoolean(), any(), eq(from), eq(to))).thenReturn(List.of(
                new Object[]{DealStage.WON, 3L, new BigDecimal("100.00")},
                new Object[]{DealStage.LOST, 2L, BigDecimal.ZERO}));
        var result = service.sales(from, to);
        assertEquals(new BigDecimal("60.00"), result.wonPercent());
        assertEquals(3, result.won());
        assertEquals(2, result.lost());
    }

    @Test
    void leavesRateUndefinedWhenNoDealsAreClosed() {
        manager();
        assertNull(service.sales(from, to).wonPercent());
    }

    @Test
    void countsOnlyActiveOverdueTasks() {
        manager();
        when(tasks.countOverdue(anyBoolean(), any(), anyList(), any())).thenReturn(2L);
        assertEquals(2, service.sales(from, to).overdueTasks());
        verify(tasks).countOverdue(eq(false), any(), eq(List.of(TaskStatus.NEW, TaskStatus.IN_PROGRESS)), any());
    }
}
