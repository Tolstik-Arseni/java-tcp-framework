package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ExecutorService;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;

public class TaskController {
    @FXML private Label status;
    @FXML private TableView<JsonNode> table;
    @FXML private TextField search;
    @FXML private ComboBox<String> filter;
    private final javafx.collections.ObservableList<JsonNode> rows = FXCollections.observableArrayList();
    private final javafx.collections.transformation.FilteredList<JsonNode> filtered =
        new javafx.collections.transformation.FilteredList<>(rows);
    @FXML private TableColumn<JsonNode, String> title, due, state, priority;
    @FXML private Button refresh, create, context, reschedule, reassign, start, complete, cancel;
    @FXML private CheckBox overdue;
    private final SimpleBooleanProperty busy = new SimpleBooleanProperty();
    private ClientApplication app;
    private CrmService service;
    private Session session;
    private ExecutorService executor;
    public void init(ClientApplication app, CrmService service, Session session, ExecutorService executor) {
        this.app = app;
        this.service = service;
        this.session = session;
        this.executor = executor;
        table.setItems(filtered);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        search.textProperty().addListener((o, a, b) -> applyFilter());
        filter.getItems().setAll("Все состояния", "Новая", "В работе", "Завершена", "Отменена");
        filter.getSelectionModel().selectFirst();
        filter.valueProperty().addListener((o, a, b) -> applyFilter());
        title.setCellValueFactory(c -> text(c.getValue().path("title").asText()));
        due.setCellValueFactory(c -> text(date(c.getValue().path("dueAt").asText())));
        state.setCellValueFactory(c -> text(translate(c.getValue().path("status").asText())));
        priority.setCellValueFactory(c -> text(translate(c.getValue().path("priority").asText())));
        start.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull().or(busy));
        complete.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull().or(busy));
        cancel.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull().or(busy));
        context.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull().or(busy));
        reschedule.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull().or(busy));
        reassign.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull().or(busy));
        create.disableProperty().bind(busy);
        boolean commercial =
            "MANAGER".equals(session.user().role()) || "TEAM_LEAD".equals(session.user().role());
        for (Button button : new Button[] {create, reschedule, reassign}) {
            button.setVisible(commercial);
            button.setManaged(commercial);
        }
        boolean leader = "TEAM_LEAD".equals(session.user().role()) || "ADMIN".equals(session.user().role());
        overdue.setVisible(leader);
        overdue.setManaged(leader);
        overdue.disableProperty().bind(busy);
        boolean canAct = !"ADMIN".equals(session.user().role());
        for (Button button : new Button[] {start, complete, cancel}) {
            button.setVisible(canAct);
            button.setManaged(canAct);
        }
        load();
    }
    private SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }
    private String date(String s) {
        try {
            return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(Instant.parse(s));
        } catch (Exception e) {
            return "—";
        }
    }
    private String translate(String s) {
        return switch (s) {
            case "NEW" -> "Новая";
            case "IN_PROGRESS" -> "В работе";
            case "COMPLETED" -> "Завершена";
            case "CANCELED" -> "Отменена";
            case "LOW" -> "Низкий";
            case "MEDIUM", "NORMAL" -> "Средний";
            case "HIGH" -> "Высокий";
            default -> "Не указан";
        };
    }
    private void applyFilter() {
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        filtered.setPredicate(item
            -> (item.path("title").asText("").toLowerCase(java.util.Locale.ROOT).contains(query))
                && (filter.getValue() == null || filter.getSelectionModel().getSelectedIndex() == 0
                    || filter.getValue().equals(translate(item.path("status").asText()))));
        status.setText("Показано: " + filtered.size());
    }
    @FXML
    private void load() {
        boolean overdueOnly = overdue.isSelected();
        run(() -> overdueOnly ? service.overdueTasks() : service.tasks(), result -> {
            rows.clear();
            result.forEach(rows::add);
            applyFilter();
        });
    }
    private record TaskOptions(JsonNode staff, JsonNode leads, JsonNode customers, JsonNode deals) {}
    @FXML
    private void create() {
        run(()
                -> new TaskOptions(service.taskAssignees(),
                    service.leads(!"MANAGER".equals(session.user().role())), service.customers(false),
                    service.deals(!"MANAGER".equals(session.user().role()))),
            options -> {
                try {
                    FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/task-form.fxml"));
                    DialogPane pane = loader.load();
                    TaskFormController form = loader.getController();
                    form.init(options.staff(), options.leads(), options.customers(), options.deals());
                    ButtonType accept = ok(pane);
                    pane.lookupButton(accept).disableProperty().bind(form.invalid());
                    FormSubmitter.show(
                        dialog(pane, "Новая задача"), accept, app, service, session, executor, () -> {
                            String title = form.title(), assignee = form.assignee(), due = form.dueAt(),
                                   priority = form.priority();
                            var target = form.target();
                            return () -> {
                                service.createTask(
                                    title, assignee, target.type(), target.id(), due, priority);
                                return null;
                            };
                        }, this::load);
                } catch (java.io.IOException e) {
                    status.setText("Не удалось открыть форму задачи.");
                }
            });
    }
    @FXML
    private void context() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        run(()
                -> item.path("assigneeId").asText().equals(session.user().id().toString())
                ? service.taskContext(item.path("id").asText())
                : null,
            value -> {
                try {
                    FXMLLoader loader =
                        new FXMLLoader(getClass().getResource("/crm/client/task-context.fxml"));
                    DialogPane pane = loader.load();
                    ((TaskContextController) loader.getController()).init(item, value);
                    dialog(pane, "Сведения для выполнения").showAndWait();
                } catch (java.io.IOException e) {
                    status.setText("Не удалось показать сведения.");
                }
            });
    }
    @FXML
    private void reschedule() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/task-reschedule.fxml"));
            DialogPane pane = loader.load();
            TaskRescheduleController form = loader.getController();
            ButtonType accept = ok(pane);
            pane.lookupButton(accept).disableProperty().bind(form.invalid());
            FormSubmitter.show(
                dialog(pane, "Перенести срок"), accept, app, service, session, executor, () -> {
                    String due = form.dueAt(), reason = form.reason();
                    return () -> {
                        service.rescheduleTask(
                            item.path("id").asText(), item.path("version").asLong(), due, reason);
                        return null;
                    };
                }, this::load);
        } catch (java.io.IOException e) {
            status.setText("Не удалось открыть форму переноса.");
        }
    }
    @FXML
    private void reassign() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        run(() -> service.taskAssignees(), staff -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/lead-assign.fxml"));
                DialogPane pane = loader.load();
                LeadAssignController form = loader.getController();
                form.setManagers(staff);
                ButtonType accept = ok(pane);
                pane.lookupButton(accept).disableProperty().bind(form.selected().isNull());
                FormSubmitter.show(
                    dialog(pane, "Переназначить задачу"), accept, app, service, session, executor, () -> {
                        String assignee = form.managerId(), reason = form.reason();
                        return () -> {
                            service.reassignTask(
                                item.path("id").asText(), item.path("version").asLong(), assignee, reason);
                            return null;
                        };
                    }, this::load);
            } catch (java.io.IOException e) {
                status.setText("Не удалось открыть форму назначения.");
            }
        });
    }
    private ButtonType ok(DialogPane pane) {
        return pane.getButtonTypes()
            .stream()
            .filter(t -> t.getButtonData() == ButtonBar.ButtonData.OK_DONE)
            .findFirst()
            .orElseThrow();
    }
    private Dialog<ButtonType> dialog(DialogPane pane, String title) {
        pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle(title);
        d.setDialogPane(pane);
        d.initOwner(table.getScene().getWindow());
        return d;
    }
    @FXML
    private void startTask() {
        JsonNode selected = table.getSelectionModel().getSelectedItem();
        if (selected == null)
            return;
        run(() -> {
            service.startTask(selected.path("id").asText(), selected.path("version").asLong());
            return null;
        }, result -> load());
    }
    @FXML
    private void completeTask() {
        finish("complete", "Завершить задачу", "Результат выполнения");
    }
    @FXML
    private void cancelTask() {
        finish("cancel", "Отменить задачу", "Причина отмены");
    }
    private void finish(String action, String heading, String field) {
        JsonNode selected = table.getSelectionModel().getSelectedItem();
        if (selected == null)
            return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/task-result.fxml"));
            DialogPane pane = loader.load();
            TaskResultController controller = loader.getController();
            controller.setLabel(field);
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            ButtonType confirm = pane.getButtonTypes()
                                     .stream()
                                     .filter(t -> t.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                                     .findFirst()
                                     .orElseThrow();
            pane.lookupButton(confirm).disableProperty().bind(controller.emptyProperty());
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle(heading);
            dialog.setDialogPane(pane);
            dialog.initOwner(table.getScene().getWindow());
            FormSubmitter.show(dialog, confirm, app, service, session, executor, () -> {
                String value = controller.value();
                return () -> {
                    service.finishTask(
                        selected.path("id").asText(), selected.path("version").asLong(), action, value);
                    return null;
                };
            }, this::load);
        } catch (java.io.IOException e) {
            status.setText("Не удалось открыть форму задачи.");
        }
    }
    private void goLogin() {
        try {
            app.showLogin();
        } catch (Exception e) {
            status.setText("Не удалось открыть окно входа.");
        }
    }
    private <T> void run(Work<T> work, java.util.function.Consumer<T> success) {
        busy.set(true);
        session.busyProperty().set(true);
        refresh.setDisable(true);
        table.setDisable(true);
        status.setText("Ожидание ответа сервера…");
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.call();
            }
        };
        task.setOnSucceeded(e -> {
            busy.set(false);
            session.busyProperty().set(false);
            refresh.setDisable(false);
            table.setDisable(false);
            status.setText("");
            success.accept(task.getValue());
        });
        task.setOnFailed(e -> {
            busy.set(false);
            session.busyProperty().set(false);
            refresh.setDisable(false);
            table.setDisable(false);
            Throwable ex = task.getException();
            app.updatePending();
            if (ex instanceof ServerException se) {
                if (se.status() == 401) {
                    goLogin();
                    return;
                }
                status.setText(se.status() == 403 ? "Недостаточно прав для операции." : se.getMessage());
            } else
                status.setText(
                    "Нет связи с сервером. Результат операции может быть неизвестен; обновите данные.");
        });
        executor.submit(task);
    }
    @FunctionalInterface
    private interface Work<T> {
        T call() throws Exception;
    }
}
