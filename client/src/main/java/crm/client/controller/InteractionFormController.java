package crm.client.controller;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class InteractionFormController {
    @FXML private ComboBox<String> type, outcome;
    @FXML private Label outcomeLabel;
    @FXML private TextArea description, result;
    public void init(boolean deal) {
        type.getItems().setAll("Звонок", "Письмо", "Встреча", "Заметка");
        outcome.getItems().setAll(
            "Другое", "Предложение представлено", "Переговоры начаты", "Условия приняты");
        outcome.getSelectionModel().selectFirst();
        outcome.setVisible(deal);
        outcome.setManaged(deal);
        outcomeLabel.setVisible(deal);
        outcomeLabel.setManaged(deal);
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(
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
    public String outcome() {
        return switch (outcome.getValue()) {
            case "Предложение представлено" -> "PROPOSAL_PRESENTED";
            case "Переговоры начаты" -> "NEGOTIATION_STARTED";
            case "Условия приняты" -> "CLIENT_ACCEPTED_TERMS";
            default -> "OTHER";
        };
    }
    public String description() {
        return description.getText().trim();
    }
    public String result() {
        return result.getText().trim();
    }
}
