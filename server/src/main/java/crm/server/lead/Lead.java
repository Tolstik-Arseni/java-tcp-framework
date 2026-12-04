package crm.server.lead;

import crm.server.auth.User;
import crm.server.customer.Customer;
import crm.server.deal.Deal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lead", indexes = @Index(name = "idx_lead_owner_status", columnList = "owner_id, status"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Lead {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Column(name = "organization_name", nullable = false, length = 200)
    private String organizationName;

    @Column(name = "contact_name", nullable = false, length = 160)
    private String contactName;

    @Column(length = 32)
    private String phone;

    @Column(length = 254)
    private String email;

    @Column(nullable = false, length = 32)
    private String source;

    @Column(nullable = false, columnDefinition = "text")
    private String need;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "converted_customer_id")
    private Customer convertedCustomer;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "converted_deal_id", unique = true)
    private Deal convertedDeal;

    @Version
    @Column(nullable = false)
    private long version;

    Lead(User owner, String organizationName, String contactName, String phone, String email,
         String source, String need, Instant createdAt) {
        this.owner = owner;
        this.organizationName = organizationName;
        this.contactName = contactName;
        this.phone = phone;
        this.email = email;
        this.source = source;
        this.need = need;
        this.createdAt = createdAt;
        this.status = "NEW";
    }

    void assignOwner(User owner) { this.owner = owner; }
    void changeStatus(String status) { this.status = status; }

    void convert(Customer customer, Deal deal) {
        if (!"QUALIFIED".equals(status) || convertedCustomer != null || convertedDeal != null)
            throw new IllegalStateException("Конверсия возможна только для квалифицированного обращения");
        convertedCustomer = customer;
        convertedDeal = deal;
        status = "CONVERTED";
    }
}
