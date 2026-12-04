package crm.server.deal;

import crm.common.dto.offering.OfferingRequest;
import crm.common.dto.offering.OfferingView;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.deal.mapper.OfferingMapper;
import crm.server.persistence.AuditLog;
import crm.server.persistence.AuditLogRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.List;
import java.time.Instant;

@Service
public class ServiceOfferingService {
    private final ServiceOfferingRepository serviceOfferingRepository;
    private final CurrentUserProvider currentUserProvider;
    private final AuditLogRepository audit;
    private final OfferingMapper mapper;

    public ServiceOfferingService(ServiceOfferingRepository serviceOfferingRepository, CurrentUserProvider currentUserProvider,
                                  AuditLogRepository audit, OfferingMapper mapper) {
        this.serviceOfferingRepository = serviceOfferingRepository;
        this.currentUserProvider = currentUserProvider;
        this.audit = audit;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<OfferingView> list(boolean includeInactive) {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() == UserRole.EXECUTOR) throw new AccessDeniedException("Недостаточно прав для просмотра каталога");
        if (includeInactive && actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Недостаточно прав для просмотра неактивных услуг");
        return mapper.toViews(includeInactive ? serviceOfferingRepository.findAll() : serviceOfferingRepository.findAllByActiveTrue());
    }

    @Transactional
    public OfferingView create(OfferingRequest request) {
        User actor = requireAdmin();
        ServiceOffering offering = new ServiceOffering(request.name(), request.description(), request.basePrice(), request.active());
        offering.revise(request.name(), request.description(), request.basePrice(), request.active());
        serviceOfferingRepository.save(offering);
        audit.save(new AuditLog(actor, "ServiceOffering", offering.getId(), "CREATE", Instant.now(), "name", null, offering.getName()));
        return mapper.toView(offering);
    }

    @Transactional
    public void update(UUID id, OfferingRequest request) {
        User actor = requireAdmin();
        ServiceOffering offering = serviceOfferingRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Услуга не найдена"));
        if (request.expectedVersion() == null || request.expectedVersion() != offering.getVersion())
            throw new IllegalStateException("Услуга изменилась; обновите данные");
        String oldName = offering.getName();
        String oldPrice = offering.getBasePrice().toPlainString();
        boolean oldActive = offering.isActive();
        offering.revise(request.name(), request.description(), request.basePrice(), request.active());
        change(actor, id, "name", oldName, offering.getName());
        change(actor, id, "basePrice", oldPrice, offering.getBasePrice().toPlainString());
        change(actor, id, "active", Boolean.toString(oldActive), Boolean.toString(offering.isActive()));
    }

    private User requireAdmin() {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.ADMIN) throw new AccessDeniedException("Управление каталогом доступно администратору");
        return actor;
    }

    private void change(User actor, UUID id, String field, String oldValue, String newValue) {
        if (!java.util.Objects.equals(oldValue, newValue))
            audit.save(new AuditLog(actor, "ServiceOffering", id, "UPDATE", Instant.now(), field, oldValue, newValue));
    }

    @Transactional(readOnly = true)
    public ServiceOffering getAvailableForDeal(UUID id) {
        return serviceOfferingRepository.findWithOptimisticLockByIdAndActiveTrue(id)
                .orElseThrow(() -> new IllegalArgumentException("Услуга не найдена или недоступна для новых предложений"));
    }
}
