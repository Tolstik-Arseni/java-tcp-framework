package crm.server.customer;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ContactPersonRepository extends JpaRepository<ContactPerson, UUID> {
    Optional<ContactPerson> findByIdAndCustomerId(UUID id, UUID customerId);
}
