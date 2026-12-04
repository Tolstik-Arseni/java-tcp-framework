package crm.server.deal;

import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.customer.ContactPerson;
import crm.server.customer.Customer;
import crm.server.lead.Lead;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "deal", indexes = {
        @Index(name = "idx_deal_owner_stage", columnList = "owner_id, stage"),
        @Index(name = "idx_deal_customer", columnList = "customer_id"),
        @Index(name = "idx_deal_contact", columnList = "contact_id"),
        @Index(name = "idx_deal_planned_close", columnList = "planned_close")
}, uniqueConstraints = @UniqueConstraint(name = "uq_deal_lead", columnNames = "lead_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Deal {
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    @Id
    @GeneratedValue
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lead_id")
    private Lead lead;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id")
    private ContactPerson contact;

    @NotBlank
    @Size(max = 200)
    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private DealStage stage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "planned_close")
    private LocalDate plannedClose;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "final_amount", precision = 14, scale = 2)
    private BigDecimal finalAmount;

    @Column(name = "loss_reason", columnDefinition = "text")
    private String lossReason;

    @Column(name = "proposal_revision", nullable = false)
    private long proposalRevision;

    @Version
    @Column(nullable = false)
    private long version;

    @Builder
    public Deal(Customer customer, User owner, Lead lead, ContactPerson contact, String title, LocalDate plannedClose) {
        if (contact != null && contact.getCustomer() != customer
                && (customer == null || customer.getId() == null
                    || !Objects.equals(customer.getId(), contact.getCustomer().getId())))
            throw new IllegalArgumentException("Контактное лицо не относится к выбранному клиенту");
        this.customer = customer;
        this.owner = owner;
        this.lead = lead;
        this.contact = contact;
        this.title = title;
        this.plannedClose = plannedClose;
        this.stage = DealStage.DISCOVERY;
        this.createdAt = Instant.now();
    }

    public BigDecimal calculateTotal(List<DealItem> items) {
        BigDecimal total = new BigDecimal("0.00");
        for (DealItem item : items) {
            if (item.isDeleted()) continue;
            Deal itemDeal = item.getDeal();
            if (itemDeal != this && (id == null || !Objects.equals(id, itemDeal.getId())))
                throw new IllegalArgumentException("Позиция относится к другой сделке");
            total = total.add(item.getAmount());
            if (total.compareTo(MAX_AMOUNT) > 0)
                throw new IllegalArgumentException("Стоимость предложения превышает допустимый предел");
        }
        return total;
    }

    void advanceProposalRevision() {
        proposalRevision = Math.incrementExact(proposalRevision);
    }

    void changeStage(DealStage nextStage, BigDecimal amount, String reason, Instant occurredAt) {
        if (!stage.allowsTransitionTo(nextStage))
            throw new IllegalStateException("Переход сделки из " + stage + " в " + nextStage + " недопустим");
        stage = nextStage;

        if (nextStage == DealStage.WON) {
            finalAmount = amount;
            closedAt = occurredAt;
        } else if (nextStage == DealStage.LOST) {
            lossReason = reason;
            closedAt = occurredAt;
        }
    }

    void assignOwner(User newOwner) {
        if (stage.isClosed()) throw new IllegalStateException("Нельзя переназначить закрытую сделку");
        if (newOwner == null || !newOwner.isActive() || newOwner.getRole() != UserRole.MANAGER)
            throw new IllegalArgumentException("Ответственным должен быть активный менеджер");
        owner = newOwner;
    }

    void updateDetails(String title, ContactPerson contact, LocalDate plannedClose) {
        if (stage.isClosed()) throw new IllegalStateException("Нельзя изменить закрытую сделку");
        if (title == null || title.isBlank() || title.length() > 200)
            throw new IllegalArgumentException("Название сделки обязательно и не должно превышать 200 символов");
        if (contact != null && contact.getCustomer() != customer
                && (customer.getId() == null || !Objects.equals(customer.getId(), contact.getCustomer().getId())))
            throw new IllegalArgumentException("Контактное лицо не относится к выбранному клиенту");
        this.title = title;
        this.contact = contact;
        this.plannedClose = plannedClose;
    }
}
