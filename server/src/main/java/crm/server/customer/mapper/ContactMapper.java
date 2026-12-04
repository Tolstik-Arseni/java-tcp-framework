package crm.server.customer.mapper;

import crm.common.dto.customer.ContactView;
import crm.server.config.MappingConfig;
import crm.server.customer.ContactPerson;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import java.util.List;

@Mapper(config = MappingConfig.class)
public interface ContactMapper {
    @Mapping(target = "customerId", source = "customer.id")
    ContactView toView(ContactPerson contact);
    List<ContactView> toViews(List<ContactPerson> contacts);
}
