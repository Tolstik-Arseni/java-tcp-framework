package crm.server.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findAllByRecipientIdOrderByCreatedAtDesc(UUID recipientId);

    Optional<Notification> findByIdAndRecipientId(UUID id, UUID recipientId);

    @Modifying
    @Query(value = """
            insert into notification (id, recipient_id, event_id, type, message, created_at, is_read)
            values (:id, :recipient, :event, :type, :message, :created, false)
            on conflict (recipient_id, event_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("recipient") UUID recipient, @Param("event") UUID event,
                       @Param("type") String type, @Param("message") String message, @Param("created") Instant created);
}
