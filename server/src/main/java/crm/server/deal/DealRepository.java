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
    @Lock(LockModeType.OPTIMISTIC)
    @Query("select deal from Deal deal where deal.id = :id")
    Optional<Deal> findForCommercialRead(@Param("id") UUID id);
    boolean existsByCustomerIdAndStageIn(UUID customerId, java.util.Collection<DealStage> stages);
    boolean existsByCustomerIdAndOwnerId(UUID customerId, UUID ownerId);

    @EntityGraph(attributePaths = "customer")
    List<Deal> findAllByOwnerId(UUID ownerId);

    @EntityGraph(attributePaths = "customer")
    @Query("select deal from Deal deal")
    List<Deal> findAllForDepartment();

    @Query("""
            select d.stage, count(d) from Deal d
            where (:allOwners = true or d.owner.id = :ownerId) group by d.stage
            """)
    List<Object[]> countByStageForAnalytics(@Param("allOwners") boolean allOwners, @Param("ownerId") UUID ownerId);

    @Query("""
            select d.stage, count(d), coalesce(sum(d.finalAmount), 0) from Deal d
            where (:allOwners = true or d.owner.id = :ownerId) and d.closedAt >= :from and d.closedAt < :to
              and d.stage in (crm.server.deal.DealStage.WON, crm.server.deal.DealStage.LOST)
            group by d.stage
            """)
    List<Object[]> closedForAnalytics(@Param("allOwners") boolean allOwners, @Param("ownerId") UUID ownerId,
                                      @Param("from") java.time.Instant from, @Param("to") java.time.Instant to);

    @Query("""
            select d.lossReason, count(d) from Deal d
            where (:allOwners = true or d.owner.id = :ownerId) and d.closedAt >= :from and d.closedAt < :to
              and d.stage = crm.server.deal.DealStage.LOST group by d.lossReason
            """)
    List<Object[]> lossReasonsForAnalytics(@Param("allOwners") boolean allOwners, @Param("ownerId") UUID ownerId,
                                           @Param("from") java.time.Instant from, @Param("to") java.time.Instant to);

    @Query(value = """
            select avg(extract(epoch from (d.closed_at - d.created_at))) from deal d
            where (:allOwners = true or d.owner_id = :ownerId) and d.closed_at >= :from and d.closed_at < :to
              and d.stage in ('WON', 'LOST')
            """, nativeQuery = true)
    Number averageClosedDurationSeconds(@Param("allOwners") boolean allOwners, @Param("ownerId") UUID ownerId,
                                        @Param("from") java.time.Instant from, @Param("to") java.time.Instant to);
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
