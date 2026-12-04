package crm.server.auth.mapper;

import crm.common.dto.user.UserView;
import crm.common.dto.user.StaffView;
import crm.common.dto.auth.CurrentUserView;
import crm.server.auth.User;
import crm.server.config.MappingConfig;
import org.mapstruct.Mapper;
import java.util.List;

@Mapper(config = MappingConfig.class)
public interface UserMapper {
    UserView toView(User user);
    List<UserView> toViews(List<User> users);

    CurrentUserView toCurrentUserView(User user);
    StaffView toStaffView(User user);
    List<StaffView> toStaffViews(List<User> users);
}
