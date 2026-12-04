package crm.server.deal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "service_offering")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ServiceOffering {
    @Id
    @GeneratedValue
    private UUID id;

    @NotBlank
    @Size(max = 200)
    @Column(nullable = false, length = 200)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    @NotNull
    @Column(name = "base_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal basePrice;

    @Column(nullable = false)
    private boolean active;

    @Version
    @Column(nullable = false)
    private long version;

    @Builder
    public ServiceOffering(String name, String description, BigDecimal basePrice, boolean active) {
        this.name = name;
        this.description = description;
        this.basePrice = basePrice;
        this.active = active;
    }

    public void deactivate() {
        active = false;
    }

    void revise(String name, String description, BigDecimal basePrice, boolean active) {
        if (name == null || name.isBlank() || name.length() > 200 || basePrice == null || basePrice.signum() < 0
                || basePrice.scale() > 2 || basePrice.precision() - basePrice.scale() > 12)
            throw new IllegalArgumentException("Некорректное название или базовая стоимость услуги");
        this.name = name;
        this.description = description;
        this.basePrice = basePrice;
        this.active = active;
    }
}
