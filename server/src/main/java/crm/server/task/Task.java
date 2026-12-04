package crm.server.task;

import crm.server.auth.User;
import crm.server.customer.Customer;
import crm.server.deal.Deal;
import crm.server.lead.Lead;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;
import java.util.Objects;

@Entity
@Table(name = "task")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Task {
    @Id @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignee_id", nullable = false)
    private User assignee;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "lead_id")
    private Lead lead;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "customer_id")
    private Customer customer;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "deal_id")
    private Deal deal;

    @Column(nullable = false, length = 200)
    private String title;
    @Column(name = "due_at", nullable = false)
    private Instant dueAt;
    @Column(name = "due_revision", nullable = false)
    private long dueRevision;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TaskKind kind = TaskKind.GENERAL;
    @Column(nullable = false, length = 24)
    private String priority;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24)
    private TaskStatus status;
    @Column(columnDefinition = "text")
    private String result;
    @Column(name = "cancel_reason", columnDefinition = "text")
    private String cancelReason;
    @Version @Column(nullable = false)
    private long version;

    public Task(User author, User assignee, Lead lead, Customer customer, Deal deal,
                String title, Instant dueAt, String priority) {
        if ((lead == null ? 0 : 1) + (customer == null ? 0 : 1) + (deal == null ? 0 : 1) != 1)
            throw new IllegalArgumentException("Задача должна относиться ровно к одному объекту");
        if (title == null || title.isBlank() || title.length() > 200 || priority == null || priority.isBlank() || priority.length() > 24)
            throw new IllegalArgumentException("Укажите название и приоритет задачи");
        this.author = Objects.requireNonNull(author);
        this.assignee = Objects.requireNonNull(assignee);
        this.lead = lead;
        this.customer = customer;
        this.deal = deal;
        this.title = title;
        this.dueAt = Objects.requireNonNull(dueAt);
        this.priority = priority;
        this.status = TaskStatus.NEW;
    }

    static Task firstContact(User author, User assignee, Lead lead, Instant dueAt, String priority) {
        Task task = new Task(author, assignee, lead, null, null, "Первый контакт", dueAt, priority);
        task.kind = TaskKind.FIRST_CONTACT;
        return task;
    }

    void start() {
        if (status != TaskStatus.NEW) throw new IllegalStateException("Задачу нельзя перевести в работу");
        status = TaskStatus.IN_PROGRESS;
    }

    void complete(String result) {
        requireActive();
        if (result == null || result.isBlank()) throw new IllegalArgumentException("Укажите результат задачи");
        this.result = result;
        status = TaskStatus.COMPLETED;
    }

    void cancel(String reason) {
        requireActive();
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Укажите причину отмены");
        cancelReason = reason;
        status = TaskStatus.CANCELED;
    }

    void reschedule(Instant dueAt, String reason) {
        requireActive();
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Укажите причину переноса срока");
        Objects.requireNonNull(dueAt, "Срок обязателен");
        if (!this.dueAt.equals(dueAt)) {
            this.dueAt = dueAt;
            dueRevision = Math.incrementExact(dueRevision);
        }
    }

    void reassign(User assignee) {
        requireActive();
        this.assignee = Objects.requireNonNull(assignee);
    }

    private void requireActive() {
        if (status != TaskStatus.NEW && status != TaskStatus.IN_PROGRESS)
            throw new IllegalStateException("Задача уже завершена или отменена");
    }
}
