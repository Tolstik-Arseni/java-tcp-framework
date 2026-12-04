package crm.common.dto.user;

import java.util.UUID;

public record UserView(UUID id, String login, String fullName, String role, boolean active, long version) { }
