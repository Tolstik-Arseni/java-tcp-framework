package crm.server.deal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
@Getter
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DealItemId implements Serializable {
    @Column(name = "deal_id", nullable = false)
    private UUID dealId;

    @Column(name = "position_no", nullable = false)
    private int positionNo;

    public DealItemId(UUID dealId, int positionNo) {
        this.dealId = dealId;
        this.positionNo = positionNo;
    }
}
