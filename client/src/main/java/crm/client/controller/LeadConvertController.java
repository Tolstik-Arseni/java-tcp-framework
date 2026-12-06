package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;

public class LeadConvertController {
    public record Choice(String id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
    @FXML private TextField title;
    @FXML private ComboBox<Choice> customer, contact;
    @FXML private CheckBox confirm;
    private Map<String, JsonNode> contacts;
    public void init(JsonNode candidates, Map<String, JsonNode> contacts) {
        this.contacts = contacts;
        customer.getItems().add(new Choice(null, "Создать новую организацию"));
        candidates.forEach(c
            -> customer.getItems().add(new Choice(c.path("id").asText(),
                c.path("name").asText() + (c.path("archived").asBoolean() ? " (в архиве)" : ""))));
        customer.valueProperty().addListener((o, old, selected) -> updateContacts(selected));
        customer.getSelectionModel().selectFirst();
    }
    private void updateContacts(Choice selected) {
        contact.getItems().clear();
        contact.getItems().add(new Choice(null, "Создать контакт из обращения"));
        if (selected != null && selected.id() != null && contacts.containsKey(selected.id()))
            contacts.get(selected.id())
                .forEach(c
                    -> contact.getItems().add(new Choice(c.path("id").asText(),
                        c.path("fullName").asText()
                            + (c.path("email").asText().isBlank() ? "" : " — " + c.path("email").asText()))));
        contact.getSelectionModel().selectFirst();
    }
    public BooleanBinding invalid() {
        return Bindings.createBooleanBinding(()
                                                 -> title.getText().isBlank() || customer.getValue() == null,
            title.textProperty(), customer.valueProperty());
    }
    public String title() {
        return title.getText().trim();
    }
    public String customerId() {
        return customer.getValue().id();
    }
    public String contactId() {
        return contact.getValue().id();
    }
    public boolean confirmNew() {
        return confirm.isSelected();
    }
}
