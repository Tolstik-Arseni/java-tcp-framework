package crm.server.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.UUID;

public interface ProcessedRequestRepository extends JpaRepository<ProcessedRequest, UUID> {
    @Modifying
    @Query(value = """
            insert into processed_request (request_id, user_id, command, request_hash, processed_at)
            values (:id, :user, :command, :hash, :now) on conflict (request_id) do nothing
            """, nativeQuery = true)
    int claim(@Param("id") UUID id, @Param("user") UUID user, @Param("command") String command,
              @Param("hash") String hash, @Param("now") Instant now);

    @Modifying
    @Query("update ProcessedRequest p set p.response = :response where p.requestId = :id")
    int storeResponse(@Param("id") UUID id, @Param("response") String response);
}
