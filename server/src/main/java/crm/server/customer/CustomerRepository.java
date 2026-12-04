package crm.server.customer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    @Query("""
            select customer from Customer customer
            where customer.archived = :archived and (customer.owner.id = :ownerId or exists
                (select deal.id from Deal deal where deal.customer = customer and deal.owner.id = :ownerId))
            """)
    List<Customer> findVisibleToManager(@Param("archived") boolean archived, @Param("ownerId") UUID ownerId);
    List<Customer> findAllByArchived(boolean archived);
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select customer from Customer customer where customer.id = :id")
    java.util.Optional<Customer> findForCommercialChange(@Param("id") UUID id);

    @Query(value = "select customer.* from customer where lower(trim(customer.name) collate \"und-x-icu\") = :name", nativeQuery = true)
    List<Customer> findByNormalizedName(@Param("name") String name);

    @Query(value = "select customer.* from customer where lower(trim(customer.domain) collate \"und-x-icu\") = :domain", nativeQuery = true)
    List<Customer> findByNormalizedDomain(@Param("domain") String domain);
}
