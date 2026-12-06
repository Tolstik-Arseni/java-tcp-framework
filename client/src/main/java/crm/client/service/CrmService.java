package crm.client.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import crm.client.model.Session;
import crm.client.network.ServerConnection;
import crm.common.dto.auth.CurrentUserView;
import crm.common.dto.auth.LoginRequest;
import java.util.Map;

public final class CrmService {
    private final ServerConnection connection;
    private final Session session;
    private final ObjectMapper json = new ObjectMapper();
    public CrmService(ServerConnection connection, Session session) {
        this.connection = connection;
        this.session = session;
    }
    public void login(String login, String password) throws Exception {
        JsonNode response =
            connection.request("POST", "/auth/login", new LoginRequest(login, password), null);
        String token = response.path("token").asText();
        if (token.isBlank())
            throw new IllegalStateException("Сервер не вернул данные авторизации");
        JsonNode profile = connection.request("GET", "/auth/me", null, token);
        session.set(token, json.treeToValue(profile, CurrentUserView.class));
    }
    public JsonNode leads(boolean all) throws Exception {
        return connection.request("GET", all ? "/leads/all" : "/leads/mine", null, session.token());
    }
    public JsonNode unassignedLeads() throws Exception {
        return connection.request("GET", "/leads/unassigned", null, session.token());
    }
    public JsonNode lead(String id) throws Exception {
        return connection.request("GET", "/leads/" + id, null, session.token());
    }
    public JsonNode customer(String id) throws Exception {
        return connection.request("GET", "/customers/" + id, null, session.token());
    }
    public JsonNode leadMatches(crm.common.dto.lead.CreateLeadRequest request) throws Exception {
        var values = new java.util.LinkedHashMap<String, String>();
        values.put("organizationName", request.organizationName());
        values.put("contactName", request.contactName());
        values.put("phone", request.phone());
        values.put("email", request.email());
        values.put("source", request.source());
        values.put("need", request.need());
        String query =
            values.entrySet()
                .stream()
                .map(e
                    -> java.net.URLEncoder.encode(e.getKey(), java.nio.charset.StandardCharsets.UTF_8) + "="
                        + java.net.URLEncoder.encode(e.getValue(), java.nio.charset.StandardCharsets.UTF_8))
                .collect(java.util.stream.Collectors.joining("&"));
        return connection.request("GET", "/leads/matches?" + query, null, session.token());
    }
    public void createLead(crm.common.dto.lead.CreateLeadRequest request) throws Exception {
        connection.request("POST", "/leads/", request, session.token());
    }
    public void recordLeadContact(String id, long version, String type, String description, String result,
        boolean established) throws Exception {
        connection.request("POST", "/leads/" + id + "/contacts",
            Map.of("type", type, "occurredAt", java.time.Instant.now().toString(), "description", description,
                "result", result, "contactEstablished", established, "expectedVersion", version),
            session.token());
    }
    public void changeLeadStatus(String id, long version, String next, String reason, boolean need,
        boolean interest) throws Exception {
        connection.request("PATCH", "/leads/" + id + "/status",
            Map.of("status", next, "reason", reason, "needConfirmed", need, "interestConfirmed", interest,
                "expectedVersion", version),
            session.token());
    }
    public JsonNode managers() throws Exception {
        return connection.request("GET", "/staff/managers", null, session.token());
    }
    public void assignLead(String id, long version, String managerId, String reason) throws Exception {
        connection.request("PUT", "/leads/" + id + "/owner",
            Map.of("managerId", managerId, "expectedVersion", version, "reason", reason), session.token());
    }
    public JsonNode conversionCandidates(String id) throws Exception {
        return connection.request("GET", "/leads/" + id + "/conversion-candidates", null, session.token());
    }
    public JsonNode customerContacts(String id) throws Exception {
        return connection.request("GET", "/customers/" + id + "/contacts", null, session.token());
    }
    public JsonNode convertLead(String id, long version, String customerId, String contactId, String title,
        boolean confirmNew) throws Exception {
        var body = new java.util.HashMap<String, Object>();
        body.put("expectedVersion", version);
        body.put("dealTitle", title);
        body.put("confirmNewCustomerDespiteMatches", confirmNew);
        body.put("customerId", customerId);
        body.put("contactId", contactId);
        return connection.request("POST", "/leads/" + id + "/convert", body, session.token());
    }
    public JsonNode customers(boolean archived) throws Exception {
        return connection.request(
            "GET", archived ? "/customers/archived" : "/customers/active", null, session.token());
    }
    public void updateCustomer(String id, long version, String name, String industry, String domain)
        throws Exception {
        connection.request("PUT", "/customers/" + id,
            Map.of("expectedVersion", version, "name", name, "industry", industry, "domain", domain),
            session.token());
    }
    public void changeArchive(String id, long version, boolean restore) throws Exception {
        connection.request("POST", "/customers/" + id + (restore ? "/restore" : "/archive"),
            Map.of("expectedVersion", version), session.token());
    }
    public void saveContact(String customerId, String contactId, Object contact) throws Exception {
        connection.request(contactId == null ? "POST" : "PUT",
            "/customers/" + customerId + "/contacts" + (contactId == null ? "" : "/" + contactId), contact,
            session.token());
    }
    public JsonNode deals(boolean all) throws Exception {
        return connection.request("GET", all ? "/deals/all" : "/deals/mine", null, session.token());
    }
    public JsonNode deal(String id) throws Exception {
        return connection.request("GET", "/deals/" + id, null, session.token());
    }
    public JsonNode offerings() throws Exception {
        return connection.request("GET", "/offerings/active", null, session.token());
    }
    public void addItem(String id, long version, String serviceId, java.math.BigDecimal quantity,
        String reason) throws Exception {
        connection.request("POST", "/deals/" + id + "/items",
            Map.of("serviceId", serviceId, "quantity", quantity, "expectedVersion", version,
                "proposalChangeReason", reason),
            session.token());
    }
    public void changeDealStage(String id, long version, long revision, String stage, String reason)
        throws Exception {
        connection.request("PATCH", "/deals/" + id + "/stage",
            Map.of("stage", stage, "reason", reason, "expectedVersion", version, "expectedProposalRevision",
                revision),
            session.token());
    }
    public void reviseItem(String id, long version, int position, java.math.BigDecimal quantity,
        java.math.BigDecimal price, String priceReason, String proposalReason, String serviceId)
        throws Exception {
        var request = new java.util.HashMap<String, Object>();
        request.put("quantity", quantity);
        request.put("agreedPrice", price);
        request.put("priceChangeReason", priceReason);
        request.put("expectedVersion", version);
        request.put("proposalChangeReason", proposalReason);
        request.put("serviceId", serviceId);
        connection.request("PATCH", "/deals/" + id + "/items/" + position, request, session.token());
    }
    public void removeItem(String id, long version, int position, String reason) throws Exception {
        connection.request("DELETE", "/deals/" + id + "/items/" + position,
            Map.of("expectedVersion", version, "proposalChangeReason", reason), session.token());
    }
    public JsonNode interactionHistory(String type, String id) throws Exception {
        return connection.request("GET",
            "lead".equals(type) ? "/leads/" + id + "/interactions" : "/interactions/" + type + "/" + id,
            null, session.token());
    }
    public void addInteraction(String type, String id, String kind, String outcome, String description,
        String result, Long revision) throws Exception {
        var body = new java.util.HashMap<String, Object>();
        body.put("type", kind);
        body.put("occurredAt", java.time.Instant.now().toString());
        body.put("description", description);
        body.put("result", result);
        if ("deals".equals(type)) {
            body.put("outcome", outcome);
            body.put("expectedProposalRevision", revision);
        }
        connection.request("POST", "/interactions/" + type + "/" + id, body, session.token());
    }
    public JsonNode taskContext(String id) throws Exception {
        return connection.request("GET", "/tasks/" + id + "/context", null, session.token());
    }
    public JsonNode overdueTasks() throws Exception {
        return connection.request("GET", "/tasks/overdue", null, session.token());
    }
    public JsonNode taskAssignees() throws Exception {
        return connection.request("GET", "/staff/task-assignees", null, session.token());
    }
    public void createTask(String title, String assigneeId, String objectType, String objectId, String dueAt,
        String priority) throws Exception {
        var body = new java.util.HashMap<String, Object>();
        body.put("title", title);
        body.put("assigneeId", assigneeId);
        body.put(objectType + "Id", objectId);
        body.put("dueAt", dueAt);
        body.put("priority", priority);
        connection.request("POST", "/tasks/", body, session.token());
    }
    public void rescheduleTask(String id, long version, String dueAt, String reason) throws Exception {
        connection.request("POST", "/tasks/" + id + "/reschedule",
            Map.of("expectedVersion", version, "dueAt", dueAt, "text", reason), session.token());
    }
    public void reassignTask(String id, long version, String assigneeId, String reason) throws Exception {
        connection.request("PUT", "/tasks/" + id + "/assignee",
            Map.of("expectedVersion", version, "assigneeId", assigneeId, "reason", reason), session.token());
    }
    public JsonNode catalog(boolean all) throws Exception {
        return connection.request("GET", all ? "/offerings/all" : "/offerings/active", null, session.token());
    }
    public void saveOffering(String id, Object request) throws Exception {
        connection.request(id == null ? "POST" : "PUT", id == null ? "/offerings/" : "/offerings/" + id,
            request, session.token());
    }
    public JsonNode users() throws Exception {
        return connection.request("GET", "/users/", null, session.token());
    }
    public void createUser(Object request) throws Exception {
        connection.request("POST", "/users/", request, session.token());
    }
    public void changeUser(String id, Object request) throws Exception {
        connection.request("PATCH", "/users/" + id, request, session.token());
    }
    public JsonNode analytics(String from, String to) throws Exception {
        return connection.request("GET",
            "/analytics/sales?from="
                + java.net.URLEncoder.encode(from, java.nio.charset.StandardCharsets.UTF_8)
                + "&to=" + java.net.URLEncoder.encode(to, java.nio.charset.StandardCharsets.UTF_8),
            null, session.token());
    }
    public void updateDeal(String id, long version, String title, String contactId, String plannedClose)
        throws Exception {
        var body = new java.util.HashMap<String, Object>();
        body.put("expectedVersion", version);
        body.put("title", title);
        body.put("contactId", contactId);
        body.put("plannedClose", plannedClose);
        connection.request("PUT", "/deals/" + id, body, session.token());
    }
    public void reassignDeal(String id, long version, String ownerId) throws Exception {
        connection.request("PUT", "/deals/" + id + "/owner",
            Map.of("expectedVersion", version, "ownerId", ownerId), session.token());
    }
    public JsonNode audit(String type, String id) throws Exception {
        return connection.request("GET", "/audit/" + type + "/" + id, null, session.token());
    }
    public JsonNode tasks() throws Exception {
        return connection.request("GET", "/tasks/mine", null, session.token());
    }
    public void startTask(String id, long version) throws Exception {
        connection.request(
            "POST", "/tasks/" + id + "/start", Map.of("expectedVersion", version), session.token());
    }
    public void finishTask(String id, long version, String action, String text) throws Exception {
        connection.request("POST", "/tasks/" + id + "/" + action,
            Map.of("expectedVersion", version, "text", text), session.token());
    }
    public JsonNode notifications() throws Exception {
        return connection.request("GET", "/notifications/mine", null, session.token());
    }
    public void markRead(String id) throws Exception {
        connection.request("PATCH", "/notifications/" + id + "/read", null, session.token());
    }
    public boolean hasPendingCommand() {
        return connection.hasPendingCommand();
    }
    public void retryPendingCommand() throws Exception {
        connection.retryPendingCommand();
    }
    public void clearPendingCommand() {
        connection.clearPendingCommand();
    }
    public void logout() throws Exception {
        connection.request("POST", "/auth/logout", null, session.token());
    }
}
