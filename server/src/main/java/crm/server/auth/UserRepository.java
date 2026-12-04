package crm.server.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByLogin(String login);

    List<User> findAllByRoleAndActiveTrue(UserRole role);

    List<User> findAllByRoleAndActiveTrueOrderByFullNameAscLoginAsc(UserRole role);

    List<User> findAllByRoleInAndActiveTrueOrderByFullNameAscLoginAsc(Collection<UserRole> roles);
}
