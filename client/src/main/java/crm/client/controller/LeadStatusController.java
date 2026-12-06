package crm.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;

public class LeadStatusController {
    @FXML private ComboBox<String> next;
    @FXML private TextArea reason;
    @FXML private CheckBox need, interest;
    @FXML
    private void initialize() {
        next.getItems().setAll("Квалифицировано", "Отклонено", "Новое", "Контакт установлен");
    }
    public String next() {
        return switch (next.getValue()) {
            case "Квалифицировано" -> "QUALIFIED";
            case "Отклонено" -> "DISQUALIFIED";
            case "Новое" -> "NEW";
            default -> "CONTACTED";
        };
    }
    public String reason() {
        return reason.getText().trim();
    }
    public boolean need() {
        return need.isSelected();
    }
    public boolean interest() {
        return interest.isSelected();
    }
    public javafx.beans.property.ReadOnlyObjectProperty<String> selected() {
        return next.valueProperty();
    }
}
