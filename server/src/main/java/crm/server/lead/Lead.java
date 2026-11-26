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
}
