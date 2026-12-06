package crm.client.controller;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;

public class TaskResultController {
    @FXML private Label fieldLabel;
    @FXML private TextArea text;
    public void setLabel(String value) {
        fieldLabel.setText(value);
    }
    public BooleanBinding emptyProperty() {
        return Bindings.createBooleanBinding(() -> text.getText().isBlank(), text.textProperty());
    }
    public String value() {
        return text.getText().trim();
    }
}
