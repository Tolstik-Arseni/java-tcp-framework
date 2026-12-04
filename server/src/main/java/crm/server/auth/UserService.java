package crm.server.auth;

import crm.common.dto.user.CreateUserRequest;
import crm.common.dto.user.UserView;
import crm.server.auth.mapper.UserMapper;
import crm.server.persistence.AuditLog;
import crm.server.persistence.AuditLogRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class UserService {
    private final UserRepository users;
    private final AuditLogRepository audit;
    private final CurrentUserProvider currentUserProvider;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper mapper;

    public UserService(UserRepository users, AuditLogRepository audit, CurrentUserProvider currentUserProvider,
                       PasswordEncoder passwordEncoder, UserMapper mapper) {
        this.users = users;
        this.audit = audit;
        this.currentUserProvider = currentUserProvider;
        this.passwordEncoder = passwordEncoder;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<UserView> list() {
        requireAdmin();
        return mapper.toViews(users.findAll());
    }

    @Transactional
    public UserView create(CreateUserRequest request) {
        User actor = requireAdmin();
        if (request == null || request.login() == null || request.login().isBlank() || request.login().length() > 64
                || request.password() == null || request.password().isBlank() || request.fullName() == null
                || request.fullName().isBlank() || request.fullName().length() > 160 || request.role() == null)
            throw new IllegalArgumentException("Укажите логин, пароль, имя и роль сотрудника");
        if (users.findByLogin(request.login()).isPresent()) throw new IllegalStateException("Логин уже занят");
        User user = users.save(User.builder().login(request.login()).passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName()).role(UserRole.valueOf(request.role())).active(true).build());
        log(actor, user, "CREATE", null, user.getRole().name());
        return mapper.toView(user);
    }

    @Transactional
    public void change(UUID id, long expectedVersion, String role, Boolean active) {
        User actor = requireAdmin();
        User user = users.findById(id).orElseThrow(() -> new IllegalArgumentException("Сотрудник не найден"));
        if (user.getVersion() != expectedVersion) throw new IllegalStateException("Учётная запись изменилась; обновите данные");
        if (role == null && active == null) throw new IllegalArgumentException("Не указаны изменения");
        if (role != null) {
            UserRole newRole = UserRole.valueOf(role);
            if (user.getRole() != newRole) {
                String old = user.getRole().name();
                user.changeRole(newRole);
                log(actor, user, "role", old, newRole.name());
            }
        }
        if (active != null && user.isActive() != active) {
            boolean old = user.isActive();
            user.changeActive(active);
            log(actor, user, "active", Boolean.toString(old), active.toString());
        }
    }

    private User requireAdmin() {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() != UserRole.ADMIN) throw new AccessDeniedException("Доступно только администратору");
        return actor;
    }

    private void log(User actor, User user, String attribute, String oldValue, String newValue) {
        audit.save(new AuditLog(actor, "User", user.getId(), "UPDATE", Instant.now(), attribute, oldValue, newValue));
    }
}
