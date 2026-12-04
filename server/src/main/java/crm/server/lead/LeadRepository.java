package crm.server.lead;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface LeadRepository extends JpaRepository<Lead, UUID> {
    @Lock(LockModeType.OPTIMISTIC)
    @EntityGraph(attributePaths = "owner")
    @Query("select lead from Lead lead where lead.id = :id")
    Optional<Lead> findForCommercialRead(@Param("id") UUID id);
    java.util.List<Lead> findAllByOwnerId(UUID ownerId);
    java.util.List<Lead> findAllByOwnerIsNull();

    @Query(value = """
            select * from lead l where l.status in ('NEW','CONTACTED','QUALIFIED') and
             (lower(trim(l.organization_name) collate "und-x-icu") = :name
              or (:email <> '' and lower(trim(l.email) collate "und-x-icu") = :email)
              or (:domain <> '' and split_part(lower(trim(l.email) collate "und-x-icu"), '@', 2) = :domain)
              or (:phone <> '' and regexp_replace(l.phone, '[^0-9]', '', 'g') = :phone))
            """, nativeQuery = true)
    java.util.List<Lead> findPossibleDuplicates(@Param("name") String name, @Param("email") String email,
                                                 @Param("domain") String domain, @Param("phone") String phone);
    @Query("""
            select count(l) from Lead l where (:allOwners = true or l.owner.id = :ownerId)
            and l.createdAt >= :from and l.createdAt < :to
            """)
    long countRegistered(@Param("allOwners") boolean allOwners, @Param("ownerId") UUID ownerId,
                         @Param("from") java.time.Instant from, @Param("to") java.time.Instant to);

    @Query("""
            select count(l) from Lead l where (:allOwners = true or l.owner.id = :ownerId)
            and l.createdAt >= :from and l.createdAt < :to and l.status = 'CONVERTED'
            """)
    long countConverted(@Param("allOwners") boolean allOwners, @Param("ownerId") UUID ownerId,
                        @Param("from") java.time.Instant from, @Param("to") java.time.Instant to);
    @Override
    @EntityGraph(attributePaths = "owner")
    Optional<Lead> findById(UUID id);
}
