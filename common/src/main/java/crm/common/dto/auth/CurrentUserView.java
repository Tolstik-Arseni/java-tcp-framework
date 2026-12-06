package crm.common.dto.auth;

import java.util.UUID;

public record CurrentUserView(UUID id, String login, String fullName, String role) { }
