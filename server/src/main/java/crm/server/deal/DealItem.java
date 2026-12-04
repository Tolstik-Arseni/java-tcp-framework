package crm.server.deal;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.PreRemove;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

@Entity
@Table(name = "deal_item", indexes = @Index(name = "idx_deal_item_service", columnList = "service_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DealItem {
    @EmbeddedId
    private DealItemId id;

    @MapsId("dealId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deal_id", nullable = false)
    private Deal deal;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private ServiceOffering service;

    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    @Digits(integer = 10, fraction = 2)
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @NotNull
    @DecimalMin("0")
    @Digits(integer = 12, fraction = 2)
    @Column(name = "agreed_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal agreedPrice;

    @Column(nullable = false)
    @ColumnDefault("false")
    private boolean deleted;

    @Version
    @Column(nullable = false)
    private long version;

    @Builder
    public DealItem(Deal deal, int positionNo, ServiceOffering service, BigDecimal quantity) {
        this.deal = Objects.requireNonNull(deal, "Сделка обязательна");
        this.service = Objects.requireNonNull(service, "Услуга обязательна");

        if (deal.getStage().isClosed())
            throw new IllegalStateException("Нельзя изменить состав закрытой сделки");

        if (!service.isActive())
            throw new IllegalArgumentException("Услуга недоступна для новых предложений");

        this.id = new DealItemId(deal.getId(), positionNo);
        this.quantity = Objects.requireNonNull(quantity, "Количество обязательно");

        if (quantity.signum() <= 0)
            throw new IllegalArgumentException("Количество должно быть больше нуля");

        this.agreedPrice = Objects.requireNonNull(service.getBasePrice(), "Базовая стоимость обязательна");

        if (agreedPrice.signum() < 0)
            throw new IllegalArgumentException("Цена не может быть отрицательной");
    }

    public BigDecimal getAmount() {
        return quantity.multiply(agreedPrice).setScale(2, RoundingMode.DOWN);
    }

    void revise(BigDecimal quantity, BigDecimal agreedPrice, String priceChangeReason) {
        if (deal.getStage().isClosed())
            throw new IllegalStateException("Нельзя изменить состав закрытой сделки");

        if (deleted) throw new IllegalStateException("Удалённую позицию нельзя изменять");

        Objects.requireNonNull(quantity, "Количество обязательно");
        Objects.requireNonNull(agreedPrice, "Цена обязательна");

        if (quantity.signum() <= 0)
            throw new IllegalArgumentException("Количество должно быть больше нуля");

        if (agreedPrice.signum() < 0)
            throw new IllegalArgumentException("Цена не может быть отрицательной");

        if (this.agreedPrice.compareTo(agreedPrice) != 0
                && (priceChangeReason == null || priceChangeReason.isBlank()))
            throw new IllegalArgumentException("Укажите причину изменения цены");

        this.quantity = quantity;
        this.agreedPrice = agreedPrice;
    }

    void markDeleted() {
        if (deal.getStage().isClosed())
            throw new IllegalStateException("Нельзя изменить состав закрытой сделки");

        if (deleted) throw new IllegalStateException("Позиция уже удалена");

        deleted = true;
    }

    void changeService(ServiceOffering service) {
        if (deal.getStage().isClosed() || deleted) throw new IllegalStateException("Позицию нельзя изменить");
        if (service == null || !service.isActive()) throw new IllegalArgumentException("Услуга недоступна для предложения");
        this.service = service;
    }

    @PreRemove
    private void preventPhysicalDeletion() {
        throw new IllegalStateException("Физическое удаление позиции сделки запрещено");
    }
}
