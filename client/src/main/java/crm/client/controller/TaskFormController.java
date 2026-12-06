package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;
public class TaskFormController {
    public record Target(String type, String id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
    @FXML private TextField title, time;
    @FXML private DatePicker date;
    @FXML private ComboBox<JsonNode> assignee;
    @FXML private ComboBox<Target> target;
    @FXML private ComboBox<String> priority;
    public void init(JsonNode staff, JsonNode leads, JsonNode customers, JsonNode deals) {
        assignee.setConverter(new StringConverter<>() {
            public String toString(JsonNode x) {
                return x == null ? "" : x.path("fullName").asText() + " (" + x.path("login").asText() + ")";
            }
            public JsonNode fromString(String s) {
                return null;
            }
        });
        staff.forEach(assignee.getItems()::add);
        leads.forEach(x
            -> target.getItems().add(new Target(
                "lead", x.path("id").asText(), "Обращение: " + x.path("organizationName").asText())));
        customers.forEach(x
            -> target.getItems().add(
                new Target("customer", x.path("id").asText(), "Клиент: " + x.path("name").asText())));
        deals.forEach(x
            -> target.getItems().add(
                new Target("deal", x.path("id").asText(), "Сделка: " + x.path("title").asText())));
        priority.getItems().setAll("Низкий", "Средний", "Высокий");
        priority.getSelectionModel().select(1);
        date.setValue(LocalDate.now());
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(
            ()
                -> {
                try {
                    return title.getText().isBlank() || assignee.getValue() == null
                        || target.getValue() == null || date.getValue() == null
                        || LocalTime.parse(time.getText(), DateTimeFormatter.ofPattern("HH:mm")) == null;
                } catch (Exception e) {
                    return true;
                }
            },
            title.textProperty(), assignee.valueProperty(), target.valueProperty(), date.valueProperty(),
            time.textProperty());
    }
    public String title() {
        return title.getText().trim();
    }
    public String assignee() {
        return assignee.getValue().path("id").asText();
    }
    public Target target() {
        return target.getValue();
    }
    public String dueAt() {
        return LocalDateTime
            .of(date.getValue(), LocalTime.parse(time.getText(), DateTimeFormatter.ofPattern("HH:mm")))
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toString();
    }
    public String priority() {
        return switch (priority.getValue()) {
            case "Низкий" -> "LOW";
            case "Высокий" -> "HIGH";
            default -> "NORMAL";
        };
    }
}
