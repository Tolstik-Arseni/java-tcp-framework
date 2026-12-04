package crm.server.customer;

import crm.server.auth.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "customer", indexes = @Index(name = "idx_customer_owner", columnList = "owner_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Customer {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 100)
    private String industry;

    @Column(length = 253)
    private String domain;

    @Column(nullable = false)
    private boolean archived;

    @Version
    @Column(nullable = false)
    private long version;

    @Builder
    public Customer(User owner, String name, String industry, String domain) {
        this.owner = owner;
        this.name = name;
        this.industry = industry;
        this.domain = domain;
    }

    void setArchived(boolean archived) {
        this.archived = archived;
    }

    void revise(String name, String industry, String domain) {
        if (archived) throw new IllegalStateException("Клиент находится в архиве");
        if (name == null || name.isBlank() || name.length() > 200 || industry != null && industry.length() > 100
                || domain != null && domain.length() > 253) throw new IllegalArgumentException("Некорректные данные клиента");
        this.name = name;
        this.industry = industry;
        this.domain = domain;
    }
}
