package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
public class TaskContextController {
    @FXML private Label organization, contact, phone, email, taskTitle, result;
    public void init(JsonNode task, JsonNode x) {
        taskTitle.setText(task.path("title").asText("—"));
        String outcome = task.path("result").asText("");
        if (outcome.isBlank())
            outcome = task.path("cancelReason").asText("");
        result.setText(outcome.isBlank() ? "—" : outcome);
        if (x == null) {
            organization.setText("—");
            contact.setText("—");
            phone.setText("—");
            email.setText("—");
            return;
        }
        organization.setText(x.path("organizationName").asText("—"));
        contact.setText(x.path("contactName").asText("—"));
        phone.setText(x.path("phone").asText("—"));
        email.setText(x.path("email").asText("—"));
    }
}
