package crm.server.auth;

import crm.common.dto.user.StaffView;
import crm.server.auth.mapper.UserMapper;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class StaffService {
    private static final Set<UserRole> TASK_ASSIGNEE_ROLES = Set.of(
            UserRole.MANAGER, UserRole.TEAM_LEAD, UserRole.EXECUTOR);

    private final UserRepository users;
    private final CurrentUserProvider currentUserProvider;
    private final UserMapper mapper;

    public StaffService(UserRepository users, CurrentUserProvider currentUserProvider, UserMapper mapper) {
        this.users = users;
        this.currentUserProvider = currentUserProvider;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<StaffView> managers() {
        User actor = currentUserProvider.currentUser();

        if (actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Справочник менеджеров доступен руководителю");

        return mapper.toStaffViews(users.findAllByRoleAndActiveTrueOrderByFullNameAscLoginAsc(UserRole.MANAGER));
    }

    @Transactional(readOnly = true)
    public List<StaffView> taskAssignees() {
        User actor = currentUserProvider.currentUser();

        if (actor.getRole() != UserRole.MANAGER && actor.getRole() != UserRole.TEAM_LEAD)
            throw new AccessDeniedException("Справочник исполнителей доступен менеджеру и руководителю");

        return mapper.toStaffViews(users.findAllByRoleInAndActiveTrueOrderByFullNameAscLoginAsc(TASK_ASSIGNEE_ROLES));
    }
}
