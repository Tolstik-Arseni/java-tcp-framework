package crm.server.persistence;

import crm.common.dto.audit.AuditView;
import crm.server.auth.CurrentUserProvider;
import crm.server.auth.UserRole;
import crm.server.persistence.mapper.AuditMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
public class AuditService {
    private final AuditLogRepository audit;
    private final CurrentUserProvider currentUserProvider;
    private final AuditMapper mapper;

    public AuditService(AuditLogRepository audit, CurrentUserProvider currentUserProvider, AuditMapper mapper) {
        this.audit = audit;
        this.currentUserProvider = currentUserProvider;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<AuditView> history(String objectType, UUID objectId) {
        UserRole role = currentUserProvider.currentUser().getRole();
        if (role != UserRole.ADMIN && role != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Просмотр аудита доступен руководителю и администратору");
        if (objectType == null || objectType.isBlank() || objectType.length() > 40)
            throw new IllegalArgumentException("Укажите тип объекта");
        return mapper.toViews(audit.findAllByObjectTypeAndObjectIdOrderByOccurredAtDesc(objectType, objectId));
    }
}
