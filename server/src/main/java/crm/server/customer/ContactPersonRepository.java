package crm.server.customer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;
import java.util.List;

public interface ContactPersonRepository extends JpaRepository<ContactPerson, UUID> {
    java.util.List<ContactPerson> findAllByCustomerId(UUID customerId);
    java.util.Optional<ContactPerson> findByCustomerIdAndPrimaryTrue(UUID customerId);
    Optional<ContactPerson> findByIdAndCustomerId(UUID id, UUID customerId);

    boolean existsByCustomerIdAndPrimaryTrue(UUID customerId);

    @Query(value = """
            select distinct customer.* from customer
            join contact_person contact on contact.customer_id = customer.id
            where lower(trim(contact.email) collate "und-x-icu") = :email
            """, nativeQuery = true)
    List<Customer> findCustomersByEmail(@Param("email") String email);

    @Query(value = """
            select distinct customer.* from customer
            join contact_person contact on contact.customer_id = customer.id
            where regexp_replace(contact.phone, '[^0-9]', '', 'g') = :phone
            """, nativeQuery = true)
    List<Customer> findCustomersByPhoneDigits(@Param("phone") String phone);
}
