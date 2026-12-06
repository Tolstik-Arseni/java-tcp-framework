package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

public class LeadAssignController {
    @FXML private ComboBox<JsonNode> manager;
    @FXML private TextArea reason;
    @FXML private Label reasonLabel;
    public void hideReason() {
        reason.setVisible(false);
        reason.setManaged(false);
        reasonLabel.setVisible(false);
        reasonLabel.setManaged(false);
    }
    public void setManagers(JsonNode values) {
        manager.setConverter(new StringConverter<>() {
            public String toString(JsonNode value) {
                return value == null
                    ? ""
                    : value.path("fullName").asText() + " (" + value.path("login").asText() + ")";
            }
            public JsonNode fromString(String value) {
                return null;
            }
        });
        values.forEach(manager.getItems()::add);
    }
    public javafx.beans.property.ReadOnlyObjectProperty<JsonNode> selected() {
        return manager.valueProperty();
    }
    public String managerId() {
        return manager.getValue().path("id").asText();
    }
    public String reason() {
        return reason.getText().trim();
    }
}
