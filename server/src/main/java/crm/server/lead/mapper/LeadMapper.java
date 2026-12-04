package crm.server.lead.mapper;

import crm.common.dto.lead.ConvertLeadResult;
import crm.common.dto.lead.CustomerMatchView;
import crm.common.dto.lead.LeadView;
import crm.common.dto.lead.LeadMatchView;
import crm.server.config.MappingConfig;
import crm.server.customer.ContactPerson;
import crm.server.customer.Customer;
import crm.server.lead.Lead;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(config = MappingConfig.class)
public interface LeadMapper {
    @Mapping(target = "leadId", source = "lead.id")
    @Mapping(target = "customerId", source = "lead.convertedCustomer.id")
    @Mapping(target = "dealId", source = "lead.convertedDeal.id")
    @Mapping(target = "contactId", source = "contact.id")
    ConvertLeadResult toConversionResult(Lead lead, ContactPerson contact);

    CustomerMatchView toCustomerMatch(Customer customer);

    List<CustomerMatchView> toCustomerMatches(List<Customer> customers);

    @Mapping(target = "ownerId", source = "owner.id")
    @Mapping(target = "convertedCustomerId", source = "convertedCustomer.id")
    @Mapping(target = "convertedDealId", source = "convertedDeal.id")
    LeadView toView(Lead lead);

    List<LeadView> toViews(List<Lead> leads);

    LeadMatchView toLeadMatch(Lead lead);
    List<LeadMatchView> toLeadMatches(List<Lead> leads);
}
