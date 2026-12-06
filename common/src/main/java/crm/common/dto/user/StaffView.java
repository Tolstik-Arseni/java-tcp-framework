package crm.common.dto.user;

import java.util.UUID;

public record StaffView(UUID id, String fullName, String login, String role) { }
