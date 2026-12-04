package crm.server.deal;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ServiceOfferingServiceTest {
    private final ServiceOfferingRepository repository = mock(ServiceOfferingRepository.class);
    private final ServiceOfferingService service = new ServiceOfferingService(repository,
            mock(crm.server.auth.CurrentUserProvider.class), mock(crm.server.persistence.AuditLogRepository.class),
            mock(crm.server.deal.mapper.OfferingMapper.class));

    @Test
    void returnsAvailableServiceForDeal() {
        UUID id = UUID.randomUUID();
        ServiceOffering offering = ServiceOffering.builder()
                .name("Разработка")
                .basePrice(new BigDecimal("100.00"))
                .active(true)
                .build();
        when(repository.findWithOptimisticLockByIdAndActiveTrue(id)).thenReturn(Optional.of(offering));

        assertSame(offering, service.getAvailableForDeal(id));
        verify(repository).findWithOptimisticLockByIdAndActiveTrue(id);
    }

    @Test
    void rejectsMissingOrUnavailableService() {
        UUID id = UUID.randomUUID();
        when(repository.findWithOptimisticLockByIdAndActiveTrue(id)).thenReturn(Optional.empty());

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.getAvailableForDeal(id));

        assertEquals("Услуга не найдена или недоступна для новых предложений", error.getMessage());
    }
}
