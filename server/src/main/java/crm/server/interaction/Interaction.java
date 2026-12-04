package crm.server.interaction;

import crm.server.auth.User;
import crm.server.customer.Customer;
import crm.server.deal.Deal;
import crm.server.lead.Lead;
import jakarta.persistence.Column;
import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "interaction", indexes = {
        @Index(name = "idx_interaction_deal_outcome", columnList = "deal_id, outcome, proposal_revision"),
        @Index(name = "idx_interaction_customer", columnList = "customer_id"),
        @Index(name = "idx_interaction_lead", columnList = "lead_id"),
        @Index(name = "idx_interaction_author", columnList = "author_id")
}, check = @CheckConstraint(name = "ck_interaction_one_target", constraint =
        "(case when lead_id is null then 0 else 1 end + "
        + "case when customer_id is null then 0 else 1 end + "
        + "case when deal_id is null then 0 else 1 end) = 1"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Interaction {
    @Id
    @GeneratedValue
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lead_id")
    private Lead lead;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deal_id")
    private Deal deal;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private InteractionType type;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private InteractionOutcome outcome;

    @NotNull
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @NotBlank
    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(columnDefinition = "text")
    private String result;

    @Column(name = "proposal_revision")
    private Long proposalRevision;

    @Version
    @Column(nullable = false)
    private long version;

    @Builder
    public Interaction(User author, Lead lead, Customer customer, Deal deal, InteractionType type,
                       InteractionOutcome outcome, Instant occurredAt, String description, String result,
                       Long proposalRevision) {
        int linkedObjects = (lead == null ? 0 : 1) + (customer == null ? 0 : 1) + (deal == null ? 0 : 1);
        if (linkedObjects != 1)
            throw new IllegalArgumentException("Взаимодействие должно быть связано ровно с одним объектом");
        this.author = Objects.requireNonNull(author, "Автор обязателен");
        this.lead = lead;
        this.customer = customer;
        this.deal = deal;
        this.type = Objects.requireNonNull(type, "Тип взаимодействия обязателен");
        this.outcome = Objects.requireNonNull(outcome, "Результат взаимодействия обязателен");
        this.occurredAt = Objects.requireNonNull(occurredAt, "Дата взаимодействия обязательна");
        this.description = description;
        this.result = result;
        this.proposalRevision = proposalRevision;
    }
}
