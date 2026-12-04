package crm.server.interaction.mapper;

import crm.common.dto.interaction.InteractionView;
import crm.server.config.MappingConfig;
import crm.server.interaction.Interaction;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(config = MappingConfig.class)
public interface InteractionMapper {
    @Mapping(target = "authorId", source = "author.id")
    @Mapping(target = "leadId", source = "lead.id")
    @Mapping(target = "customerId", source = "customer.id")
    @Mapping(target = "dealId", source = "deal.id")
    InteractionView toView(Interaction interaction);

    List<InteractionView> toViews(List<Interaction> interactions);
}
