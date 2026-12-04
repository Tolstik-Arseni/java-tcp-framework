package crm.server.customer;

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
@Table(name = "contact_person", indexes = @Index(name = "idx_contact_customer", columnList = "customer_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContactPerson {
    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "full_name", nullable = false, length = 160)
    private String fullName;

    @Column(length = 32)
    private String phone;

    @Column(length = 254)
    private String email;

    @Column(length = 160)
    private String position;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Version
    @Column(nullable = false)
    private long version;

    @Builder
    public ContactPerson(Customer customer, String fullName, String phone, String email, String position, boolean primary) {
        this.customer = customer;
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.position = position;
        this.primary = primary;
    }

    void revise(String fullName, String phone, String email, String position, boolean primary) {
        if (customer.isArchived()) throw new IllegalStateException("Клиент находится в архиве");
        if (fullName == null || fullName.isBlank() || fullName.length() > 160
                || phone != null && phone.length() > 32 || email != null && email.length() > 254
                || position != null && position.length() > 160)
            throw new IllegalArgumentException("Некорректные данные контактного лица");
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.position = position;
        this.primary = primary;
    }

    void clearPrimary() { primary = false; }
}
