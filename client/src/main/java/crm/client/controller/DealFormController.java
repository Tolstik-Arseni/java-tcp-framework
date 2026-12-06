package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class DealFormController {
    public record Contact(String id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
    @FXML private TextField title;
    @FXML private ComboBox<Contact> contact;
    @FXML private DatePicker planned;
    public void init(JsonNode deal, JsonNode contacts) {
        title.setText(deal.path("title").asText());
        contact.getItems().add(new Contact(null, "Не выбрано"));
        contacts.forEach(
            c -> contact.getItems().add(new Contact(c.path("id").asText(), c.path("fullName").asText())));
        String current = deal.path("contactId").asText("");
        contact.getItems()
            .stream()
            .filter(c -> current.equals(c.id()))
            .findFirst()
            .ifPresentOrElse(contact::setValue, () -> contact.getSelectionModel().selectFirst());
        if (!deal.path("plannedClose").isNull() && !deal.path("plannedClose").isMissingNode())
            planned.setValue(LocalDate.parse(deal.path("plannedClose").asText()));
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(
            () -> title.getText().isBlank(), title.textProperty());
    }
    public String title() {
        return title.getText().trim();
    }
    public String contactId() {
        return contact.getValue().id();
    }
    public String planned() {
        return planned.getValue() == null ? null : planned.getValue().toString();
    }
}
