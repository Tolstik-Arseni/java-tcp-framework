package crm.server.interaction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import java.util.List;
import java.util.UUID;

public interface InteractionRepository extends JpaRepository<Interaction, UUID> {
    boolean existsByDealIdAndOutcome(UUID dealId, InteractionOutcome outcome);
    boolean existsByLeadIdAndOutcome(UUID leadId, InteractionOutcome outcome);

    boolean existsByDealIdAndOutcomeAndProposalRevision(UUID dealId, InteractionOutcome outcome, Long proposalRevision);

    boolean existsByDealIdAndOutcomeAndProposalRevisionAndOccurredAtLessThanEqual(
            UUID dealId, InteractionOutcome outcome, Long proposalRevision, java.time.Instant occurredAt);

    @EntityGraph(attributePaths = "author")
    List<Interaction> findAllByDealIdOrderByOccurredAtDesc(UUID dealId);

    @EntityGraph(attributePaths = "author")
    List<Interaction> findAllByLeadIdOrderByOccurredAtDesc(UUID leadId);

    @EntityGraph(attributePaths = "author")
    List<Interaction> findAllByCustomerIdOrderByOccurredAtDesc(UUID customerId);
}
