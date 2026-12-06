package crm.client.controller;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
public class ConfirmController {
    @FXML private Label message;
    public void setMessage(String value) {
        message.setText(value);
    }
}
