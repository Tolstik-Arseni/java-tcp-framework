package crm.server.deal;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ServiceOfferingService {
    private final ServiceOfferingRepository serviceOfferingRepository;

    public ServiceOfferingService(ServiceOfferingRepository serviceOfferingRepository) {
        this.serviceOfferingRepository = serviceOfferingRepository;
    }

    @Transactional(readOnly = true)
    public ServiceOffering getAvailableForDeal(UUID id) {
        return serviceOfferingRepository.findWithOptimisticLockByIdAndActiveTrue(id)
                .orElseThrow(() -> new IllegalArgumentException("Услуга не найдена или недоступна для новых предложений"));
    }
}
