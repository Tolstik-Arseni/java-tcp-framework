package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class LeadDetailController {
    @FXML private Label organization, contact, phone, email, source, state, owner, created;
    @FXML private Button history, assign, contactAction, change, convert;
    @FXML private TextArea need;
    public void init(JsonNode x) {
        organization.setText(x.path("organizationName").asText("—"));
        contact.setText(x.path("contactName").asText("—"));
        phone.setText(value(x, "phone"));
        email.setText(value(x, "email"));
        source.setText(switch (value(x, "source")) {
            case "PHONE" -> "Телефон";
            case "EMAIL" -> "Электронная почта";
            case "WEBSITE", "WEB", "SITE" -> "Сайт";
            case "REFERRAL" -> "Рекомендация";
            case "PERSONAL", "DIRECT" -> "Личный контакт";
            default -> value(x, "source");
        });
        need.setText(x.path("need").asText(""));
        state.setText(LeadController.statusName(x.path("status").asText()));
        owner.setText(x.path("ownerId").isNull() || x.path("ownerId").isMissingNode()
                ? "Не назначен"
                : "Сотрудник недоступен");
        try {
            created.setText(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                    .withZone(java.time.ZoneId.systemDefault())
                    .format(java.time.Instant.parse(x.path("createdAt").asText())));
        } catch (Exception e) {
            created.setText("—");
        }
        for (Button button : new Button[] {history, assign, contactAction, change, convert}) {
            button.setManaged(false);
            button.setVisible(false);
        }
    }
    public void actions(String ownerName, String role, Runnable historyAction, Runnable assignAction,
        Runnable contactOperation, Runnable statusAction, Runnable convertAction) {
        owner.setText(ownerName);
        setup(history, true, historyAction);
        setup(assign, "TEAM_LEAD".equals(role), assignAction);
        boolean commercial = !"ADMIN".equals(role);
        setup(contactAction, commercial, contactOperation);
        setup(change, commercial, statusAction);
        setup(convert, commercial, convertAction);
    }
    private void setup(Button button, boolean visible, Runnable action) {
        button.setVisible(visible);
        button.setManaged(visible);
        button.setOnAction(event -> {
            button.getScene().getWindow().hide();
            javafx.application.Platform.runLater(action);
        });
    }
    private String value(JsonNode x, String key) {
        JsonNode v = x.path(key);
        return v.isNull() || v.isMissingNode() || v.asText().isBlank() ? "—" : v.asText();
    }
}
