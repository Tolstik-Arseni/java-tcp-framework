package crm.client.controller;
import java.time.*;
import java.time.format.DateTimeFormatter;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class TaskRescheduleController {
    @FXML private DatePicker date;
    @FXML private TextField time;
    @FXML private TextArea reason;
    @FXML
    private void initialize() {
        date.setValue(LocalDate.now());
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(() -> {
            try {
                return date.getValue() == null || reason.getText().isBlank()
                    || LocalTime.parse(time.getText(), DateTimeFormatter.ofPattern("HH:mm")) == null;
            } catch (Exception e) {
                return true;
            }
        }, date.valueProperty(), time.textProperty(), reason.textProperty());
    }
    public String dueAt() {
        return LocalDateTime
            .of(date.getValue(), LocalTime.parse(time.getText(), DateTimeFormatter.ofPattern("HH:mm")))
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toString();
    }
    public String reason() {
        return reason.getText().trim();
    }
}
