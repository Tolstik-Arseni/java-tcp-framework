package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
public class CustomerDetailController {
    @FXML private Label name, industry, domain, state;
    public void init(JsonNode x) {
        name.setText(value(x, "name"));
        industry.setText(value(x, "industry"));
        domain.setText(value(x, "domain"));
        state.setText(x.path("archived").asBoolean() ? "В архиве" : "Действующий");
    }
    private String value(JsonNode x, String key) {
        JsonNode v = x.path(key);
        return v.isNull() || v.isMissingNode() || v.asText().isBlank() ? "—" : v.asText();
    }
}
