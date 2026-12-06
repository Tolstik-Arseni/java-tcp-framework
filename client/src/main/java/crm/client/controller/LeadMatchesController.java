package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import javafx.beans.property.BooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class LeadMatchesController {
    public record Match(String type, String id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
    @FXML private ListView<Match> matches;
    @FXML private CheckBox confirm;
    public void setMatches(JsonNode result) {
        result.path("leads").forEach(item
            -> matches.getItems().add(new Match(
                "lead", item.path("id").asText(), "Обращение: " + item.path("organizationName").asText())));
        result.path("customers")
            .forEach(item
                -> matches.getItems().add(new Match("customer", item.path("id").asText(),
                    "Клиент: " + item.path("name").asText()
                        + (item.path("archived").asBoolean() ? " (в архиве)" : ""))));
    }
    public BooleanProperty confirmed() {
        return confirm.selectedProperty();
    }
    public javafx.beans.property.ReadOnlyObjectProperty<Match> selected() {
        return matches.getSelectionModel().selectedItemProperty();
    }
    public Match match() {
        return matches.getSelectionModel().getSelectedItem();
    }
}
