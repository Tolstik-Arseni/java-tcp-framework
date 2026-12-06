package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.stage.Window;

public class AuditController {
    @FXML private TableView<JsonNode> table;
    @FXML private TableColumn<JsonNode, String> date, actor, operation, attribute, before, after;
    @FXML private Label status;
    private final Map<String, String> employeeNames = new HashMap<>();
    private record AuditData(JsonNode entries, JsonNode employees, boolean employeesUnavailable) {}
    public static void show(ClientApplication app, CrmService service, Session session,
        ExecutorService executor, String type, String id, Window owner) throws IOException {
        FXMLLoader loader = new FXMLLoader(AuditController.class.getResource("/crm/client/audit.fxml"));
        DialogPane pane = loader.load();
        AuditController controller = loader.getController();
        pane.getStylesheets().add(AuditController.class.getResource("/crm/client/app.css").toExternalForm());
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("История изменений");
        dialog.setDialogPane(pane);
        dialog.initOwner(owner);
        pane.lookupButton(pane.getButtonTypes().getFirst()).disableProperty().bind(session.busyProperty());
        dialog.setOnCloseRequest(event -> {
            if (session.busyProperty().get())
                event.consume();
        });
        controller.init(app, service, session, executor, type, id);
        dialog.showAndWait();
    }
    private void init(ClientApplication app, CrmService service, Session session, ExecutorService executor,
        String type, String id) {
        date.setCellValueFactory(c -> text(dateValue(c.getValue().path("occurredAt").asText())));
        actor.setCellValueFactory(c -> text(actorName(c.getValue().path("actorId"), employeeNames)));
        operation.setCellValueFactory(c -> text(operationName(c.getValue().path("operation").asText())));
        attribute.setCellValueFactory(c -> text(attributeName(c.getValue().path("attribute").asText())));
        before.setCellValueFactory(c -> text(value(c.getValue().path("oldValue"))));
        after.setCellValueFactory(c -> text(value(c.getValue().path("newValue"))));
        session.busyProperty().set(true);
        status.setText("Ожидание ответа сервера…");
        Task<AuditData> work = new Task<>() {
            @Override
            protected AuditData call() throws Exception {
                JsonNode entries = service.audit(type, id);
                try {
                    JsonNode employees =
                        "ADMIN".equals(session.user().role()) ? service.users() : service.taskAssignees();
                    return new AuditData(entries, employees, false);
                } catch (ServerException e) {
                    if (e.status() == 401)
                        throw e;
                    return new AuditData(entries, null, true);
                } catch (IOException e) {
                    return new AuditData(entries, null, true);
                }
            }
        };
        work.setOnSucceeded(e -> {
            session.busyProperty().set(false);
            var rows = FXCollections.<JsonNode>observableArrayList();
            AuditData data = work.getValue();
            employeeNames.clear();
            employeeNames.put(session.user().id().toString(), session.user().fullName());
            if (data.employees() != null)
                data.employees().forEach(employee -> {
                    String name = employee.path("fullName").asText("");
                    if (!name.isBlank())
                        employeeNames.put(employee.path("id").asText(), name);
                });
            data.entries().forEach(rows::add);
            table.setItems(rows);
            status.setText("Изменений: " + rows.size()
                + (data.employeesUnavailable()
                        ? ". Не удалось загрузить список сотрудников; имена некоторых инициаторов недоступны."
                        : ""));
        });
        work.setOnFailed(e -> {
            session.busyProperty().set(false);
            Throwable ex = work.getException();
            if (ex instanceof ServerException se && se.status() == 401) {
                Window window = table.getScene().getWindow();
                while (window instanceof javafx.stage.Stage stage && stage.getOwner() != null) {
                    window.hide();
                    window = stage.getOwner();
                }
                try {
                    app.showLogin();
                } catch (Exception ignored) {
                    status.setText("Не удалось открыть окно входа.");
                }
                return;
            }
            status.setText(ex instanceof ServerException se ? se.getMessage() : "Нет связи с сервером.");
        });
        executor.submit(work);
    }
    private SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }
    static String actorName(JsonNode actorId, Map<String, String> employeeNames) {
        if (actorId.isNull() || actorId.isMissingNode() || actorId.asText().isBlank())
            return "Не указан";
        return employeeNames.getOrDefault(actorId.asText(), "Имя недоступно");
    }
    static String operationName(String value) {
        return switch (value) {
            case "CREATE" -> "Создание";
            case "UPDATE" -> "Изменение";
            case "CONVERT" -> "Конверсия";
            default -> "Другое действие";
        };
    }
    private String dateValue(String s) {
        try {
            return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(Instant.parse(s));
        } catch (Exception e) {
            return "—";
        }
    }
    private String attributeName(String s) {
        return switch (s) {
            case "status" -> "Состояние";
            case "stage" -> "Этап сделки";
            case "name" -> "Наименование";
            case "industry" -> "Отрасль";
            case "domain" -> "Домен";
            case "archived" -> "Архивирование";
            case "ownerId", "assigneeId" -> "Ответственный";
            case "dueAt", "DUE_AT" -> "Срок";
            case "role" -> "Роль";
            case "active" -> "Активность";
            case "STATUS" -> "Состояние";
            default -> "Изменение данных";
        };
    }
    private String value(JsonNode node) {
        if (node.isMissingNode() || node.isNull() || node.asText().isBlank())
            return "—";
        String s = node.asText();
        if (s.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"))
            return "Изменено";
        return switch (s) {
            case "true" -> "Да";
            case "false" -> "Нет";
            case "NEW" -> "Новое";
            case "CONTACTED" -> "Контакт установлен";
            case "QUALIFIED" -> "Квалифицировано";
            case "DISQUALIFIED" -> "Отклонено";
            case "CONVERTED" -> "Конвертировано";
            case "DISCOVERY", "PROPOSAL", "NEGOTIATION", "WON", "LOST" -> DealController.stageName(s);
            case "ADMIN", "MANAGER", "TEAM_LEAD", "EXECUTOR" -> UserFormController.roleName(s);
            case "IN_PROGRESS" -> "В работе";
            case "COMPLETED" -> "Завершена";
            case "CANCELED" -> "Отменена";
            default -> s;
        };
    }
}
