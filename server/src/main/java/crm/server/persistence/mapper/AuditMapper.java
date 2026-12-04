package crm.server.persistence.mapper;

import crm.common.dto.audit.AuditView;
import crm.server.config.MappingConfig;
import crm.server.persistence.AuditLog;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import java.util.List;

@Mapper(config = MappingConfig.class)
public interface AuditMapper {
    @Mapping(target = "actorId", source = "actor.id")
    AuditView toView(AuditLog log);
    List<AuditView> toViews(List<AuditLog> entries);
}
