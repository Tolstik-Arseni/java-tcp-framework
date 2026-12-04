package crm.common.dto.task;

import java.util.UUID;

public record TaskContextView(UUID taskId, String objectType, UUID objectId, String organizationName,
                              String contactName, String phone, String email) { }
