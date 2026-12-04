package crm.server.deal.mapper;

import crm.common.dto.offering.OfferingView;
import crm.server.config.MappingConfig;
import crm.server.deal.ServiceOffering;
import org.mapstruct.Mapper;
import java.util.List;

@Mapper(config = MappingConfig.class)
public interface OfferingMapper {
    OfferingView toView(ServiceOffering offering);
    List<OfferingView> toViews(List<ServiceOffering> offerings);
}
