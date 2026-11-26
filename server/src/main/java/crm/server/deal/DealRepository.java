package crm.server.deal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.UUID;
import java.util.Optional;

public interface DealRepository extends JpaRepository<Deal, UUID> {
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select deal from Deal deal where deal.id = :id")
    Optional<Deal> findForItemChange(@Param("id") UUID id);

    @EntityGraph(attributePaths = "customer")
    @Query("""
            select deal from Deal deal
            where deal.owner.id = :ownerId
              and deal.stage in (crm.server.deal.DealStage.DISCOVERY,
                                 crm.server.deal.DealStage.PROPOSAL,
                                 crm.server.deal.DealStage.NEGOTIATION)
            """)
    List<Deal> findActiveByOwnerId(@Param("ownerId") UUID ownerId);
}
