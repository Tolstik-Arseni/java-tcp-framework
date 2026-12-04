package crm.server.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    boolean existsByCustomerIdAndStatusIn(UUID customerId, Collection<TaskStatus> statuses);
    java.util.List<Task> findAllByAssigneeIdOrderByDueAt(UUID assigneeId);

    @Lock(LockModeType.OPTIMISTIC)
    @EntityGraph(attributePaths = "assignee")
    @Query("select t from Task t where t.status in :statuses and t.dueAt <= :until")
    java.util.List<Task> findDueForReminder(@Param("statuses") Collection<TaskStatus> statuses, @Param("until") Instant until);

    @Query("""
            select count(t) from Task t where (:allOwners = true or t.assignee.id = :ownerId)
            and t.status in :statuses and t.dueAt < :now
            """)
    long countOverdue(@Param("allOwners") boolean allOwners, @Param("ownerId") UUID ownerId,
                      @Param("statuses") Collection<TaskStatus> statuses, @Param("now") Instant now);

    @EntityGraph(attributePaths = {"author", "assignee"})
    java.util.List<Task> findAllByStatusInAndDueAtBeforeOrderByDueAt(Collection<TaskStatus> statuses, Instant now);

    java.util.List<Task> findAllByLeadIdAndKindAndStatusIn(UUID leadId, TaskKind kind, Collection<TaskStatus> statuses);
}
