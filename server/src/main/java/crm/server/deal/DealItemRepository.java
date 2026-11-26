package crm.server.deal;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DealItemRepository extends JpaRepository<DealItem, DealItemId> {
    @EntityGraph(attributePaths = "service")
    List<DealItem> findAllByIdDealIdAndDeletedFalseOrderByIdPositionNo(UUID dealId);

    Optional<DealItem> findByIdAndDeletedFalse(DealItemId id);

    @Query("select coalesce(max(item.id.positionNo), 0) from DealItem item where item.id.dealId = :dealId")
    int findLastPositionNo(@Param("dealId") UUID dealId);

    @Override
    default void deleteAllInBatch() {
        throw new UnsupportedOperationException("Физическое удаление позиций сделки запрещено");
    }

    @Override
    default void deleteAllInBatch(Iterable<DealItem> entities) {
        throw new UnsupportedOperationException("Физическое удаление позиций сделки запрещено");
    }

    @Override
    default void deleteAllByIdInBatch(Iterable<DealItemId> ids) {
        throw new UnsupportedOperationException("Физическое удаление позиций сделки запрещено");
    }

    @Override
    default void deleteInBatch(Iterable<DealItem> entities) {
        throw new UnsupportedOperationException("Физическое удаление позиций сделки запрещено");
    }
}
