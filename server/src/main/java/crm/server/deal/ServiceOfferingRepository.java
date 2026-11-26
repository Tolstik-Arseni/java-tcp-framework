package crm.server.deal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, UUID> {
    Optional<ServiceOffering> findByIdAndActiveTrue(UUID id);

    @Lock(LockModeType.OPTIMISTIC)
    Optional<ServiceOffering> findWithOptimisticLockByIdAndActiveTrue(UUID id);

    List<ServiceOffering> findAllByActiveTrue();
}
