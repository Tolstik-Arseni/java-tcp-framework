package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import crm.common.dto.user.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class UserFormController {
    @FXML private Label nameLabel, loginLabel, passwordLabel;
    @FXML private TextField name, login;
    @FXML private PasswordField password;
    @FXML private ComboBox<String> role;
    @FXML private CheckBox active;
    private boolean create;
    public void init(JsonNode item) {
        role.getItems().setAll("Администратор", "Менеджер", "Руководитель", "Исполнитель");
        create = item == null;
        for (var n : new javafx.scene.Node[] {nameLabel, loginLabel, passwordLabel, name, login, password}) {
            n.setVisible(create);
            n.setManaged(create);
        }
        active.setVisible(!create);
        active.setManaged(!create);
        if (item != null) {
            role.setValue(roleName(item.path("role").asText()));
            active.setSelected(item.path("active").asBoolean());
        }
    }
    public static String roleName(String s) {
        return switch (s) {
            case "ADMIN" -> "Администратор";
            case "MANAGER" -> "Менеджер";
            case "TEAM_LEAD" -> "Руководитель";
            case "EXECUTOR" -> "Исполнитель";
            default -> "Неизвестно";
        };
    }
    private String role() {
        return switch (role.getValue()) {
            case "Администратор" -> "ADMIN";
            case "Менеджер" -> "MANAGER";
            case "Руководитель" -> "TEAM_LEAD";
            default -> "EXECUTOR";
        };
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(()
                                                                      -> role.getValue() == null
                || create
                    && (name.getText().isBlank() || login.getText().isBlank()
                        || password.getText().isBlank()),
            role.valueProperty(), name.textProperty(), login.textProperty(), password.textProperty());
    }
    public CreateUserRequest create() {
        return new CreateUserRequest(
            login.getText().trim(), password.getText(), name.getText().trim(), role());
    }
    public ChangeUserRequest change(long version) {
        return new ChangeUserRequest(version, role(), active.isSelected());
    }
    public void clearPassword() {
        password.clear();
    }
}
