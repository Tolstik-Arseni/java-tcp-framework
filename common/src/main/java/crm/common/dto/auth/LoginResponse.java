package crm.common.dto.auth;

public record LoginResponse(String token, String expiresAt) { }
