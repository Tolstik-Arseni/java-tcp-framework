package crm.server.notification.mapper;

import crm.common.dto.notification.NotificationView;
import crm.server.config.MappingConfig;
import crm.server.notification.Notification;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(config = MappingConfig.class)
public interface NotificationMapper {
    @Mapping(target = "recipientId", source = "recipient.id")
    NotificationView toView(Notification notification);

    List<NotificationView> toViews(List<Notification> notifications);
}
