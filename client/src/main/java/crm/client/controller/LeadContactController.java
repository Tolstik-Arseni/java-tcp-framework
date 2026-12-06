package crm.client.controller;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class LeadContactController {
    @FXML private ComboBox<String> type;
    @FXML private TextArea description, result;
    @FXML private CheckBox established;
    @FXML
    private void initialize() {
        type.getItems().setAll("Звонок", "Письмо", "Встреча", "Заметка");
    }
    public BooleanBinding invalid() {
        return Bindings.createBooleanBinding(
            ()
                -> type.getValue() == null || description.getText().isBlank(),
            type.valueProperty(), description.textProperty());
    }
    public String type() {
        return switch (type.getValue()) {
            case "Звонок" -> "CALL";
            case "Письмо" -> "EMAIL";
            case "Встреча" -> "MEETING";
            default -> "NOTE";
        };
    }
    public String description() {
        return description.getText().trim();
    }
    public String result() {
        return result.getText().trim();
    }
    public boolean established() {
        return established.isSelected();
    }
}
