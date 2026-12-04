package crm.server.deal.mapper;

import crm.common.dto.deal.DealItemView;
import crm.common.dto.deal.DealSummary;
import crm.server.config.MappingConfig;
import crm.server.deal.Deal;
import crm.server.deal.DealItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.math.BigDecimal;
import java.util.List;

@Mapper(config = MappingConfig.class)
public interface DealMapper {
    @Mapping(target = "customerId", source = "customer.id")
    DealSummary toSummary(Deal deal);

    List<DealSummary> toSummaries(List<Deal> deals);

    @Mapping(target = "positionNo", source = "item.id.positionNo")
    @Mapping(target = "serviceId", source = "item.service.id")
    @Mapping(target = "serviceName", source = "item.service.name")
    @Mapping(target = "quantity", source = "item.quantity")
    @Mapping(target = "agreedPrice", source = "item.agreedPrice")
    @Mapping(target = "version", source = "item.version")
    @Mapping(target = "amount", source = "amount")
    DealItemView toItemView(DealItem item, BigDecimal amount);
}
