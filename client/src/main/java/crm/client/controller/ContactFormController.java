package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import crm.common.dto.customer.ContactRequest;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class ContactFormController {
    @FXML private TextField name, phone, email, position;
    @FXML private CheckBox primary;
    public void init(JsonNode value) {
        if (value == null)
            return;
        name.setText(value.path("fullName").asText(""));
        phone.setText(value.path("phone").asText(""));
        email.setText(value.path("email").asText(""));
        position.setText(value.path("position").asText(""));
        primary.setSelected(value.path("primary").asBoolean());
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(
            () -> name.getText().isBlank(), name.textProperty());
    }
    public ContactRequest value(Long version) {
        return new ContactRequest(name.getText().trim(), phone.getText().trim(), email.getText().trim(),
            position.getText().trim(), primary.isSelected(), version);
    }
}
