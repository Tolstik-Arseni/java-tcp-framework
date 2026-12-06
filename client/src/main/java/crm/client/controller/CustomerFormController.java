package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import javafx.fxml.FXML;
import javafx.scene.control.TextField;

public class CustomerFormController {
    @FXML private TextField name, industry, domain;
    public void init(JsonNode value) {
        name.setText(value.path("name").asText(""));
        industry.setText(value.path("industry").asText(""));
        domain.setText(value.path("domain").asText(""));
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(
            () -> name.getText().isBlank(), name.textProperty());
    }
    public String name() {
        return name.getText().trim();
    }
    public String industry() {
        return industry.getText().trim();
    }
    public String domain() {
        return domain.getText().trim();
    }
}
