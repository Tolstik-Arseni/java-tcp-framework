package crm.server.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "actor")
    java.util.List<AuditLog> findAllByObjectTypeAndObjectIdOrderByOccurredAtDesc(String objectType, UUID objectId);
}
