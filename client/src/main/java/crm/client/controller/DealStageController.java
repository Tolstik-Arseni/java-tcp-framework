package crm.client.controller;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class DealStageController {
    @FXML private ComboBox<String> next;
    @FXML private TextArea reason;
    @FXML
    private void initialize() {
        next.getItems().setAll("Предложение", "Переговоры", "Успешно завершена", "Закрыта с отказом");
    }
    public javafx.beans.property.ReadOnlyObjectProperty<String> selected() {
        return next.valueProperty();
    }
    public String stage() {
        return switch (next.getValue()) {
            case "Предложение" -> "PROPOSAL";
            case "Переговоры" -> "NEGOTIATION";
            case "Успешно завершена" -> "WON";
            default -> "LOST";
        };
    }
    public String reason() {
        return reason.getText().trim();
    }
}
