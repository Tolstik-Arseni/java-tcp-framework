package crm.server.auth;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {
    @Override
    @EntityGraph(attributePaths = "user")
    Optional<UserSession> findById(UUID id);
}
