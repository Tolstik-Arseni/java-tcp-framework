package crm.server.interaction;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InteractionRepository extends JpaRepository<Interaction, UUID> {
    boolean existsByDealIdAndOutcome(UUID dealId, InteractionOutcome outcome);
}
