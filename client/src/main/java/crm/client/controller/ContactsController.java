package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;

public class ContactsController {
    @FXML private TableView<JsonNode> table;
    @FXML private TableColumn<JsonNode, String> name, phone, email, primary;
    @FXML private Button add, edit;
    @FXML private Label status;
    private ClientApplication app;
    private CrmService service;
    private Session session;
    private ExecutorService executor;
    private String customerId;
    public void init(ClientApplication app, CrmService service, Session session, ExecutorService executor,
        String customerId, boolean canEdit) {
        this.app = app;
        this.service = service;
        this.session = session;
        this.executor = executor;
        this.customerId = customerId;
        name.setCellValueFactory(c -> text(c.getValue().path("fullName").asText("")));
        phone.setCellValueFactory(c -> text(c.getValue().path("phone").asText("")));
        email.setCellValueFactory(c -> text(c.getValue().path("email").asText("")));
        primary.setCellValueFactory(c -> text(c.getValue().path("primary").asBoolean() ? "Да" : "Нет"));
        add.setVisible(canEdit);
        add.setManaged(canEdit);
        edit.setVisible(canEdit);
        edit.setManaged(canEdit);
        edit.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        load();
    }
    private SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value);
    }
    private void load() {
        run(() -> service.customerContacts(customerId), result -> {
            var rows = FXCollections.<JsonNode>observableArrayList();
            result.forEach(rows::add);
            table.setItems(rows);
            status.setText("Контактов: " + rows.size());
        });
    }
    @FXML
    private void add() {
        form(null);
    }
    @FXML
    private void edit() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item != null)
            form(item);
    }
    private void form(JsonNode item) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/contact-form.fxml"));
            DialogPane pane = loader.load();
            ContactFormController form = loader.getController();
            form.init(item);
            ButtonType accept = pane.getButtonTypes()
                                    .stream()
                                    .filter(t -> t.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                                    .findFirst()
                                    .orElseThrow();
            pane.lookupButton(accept).disableProperty().bind(form.invalid());
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle(item == null ? "Новое контактное лицо" : "Изменить контактное лицо");
            dialog.setDialogPane(pane);
            dialog.initOwner(table.getScene().getWindow());
            FormSubmitter.show(dialog, accept, app, service, session, executor, () -> {
                var request = form.value(item == null ? null : item.path("version").asLong());
                String id = item == null ? null : item.path("id").asText();
                return () -> {
                    service.saveContact(customerId, id, request);
                    return null;
                };
            }, this::load);
        } catch (IOException e) {
            status.setText("Не удалось открыть форму контакта.");
        }
    }
    private <T> void run(Work<T> operation, Consumer<T> success) {
        session.busyProperty().set(true);
        add.setDisable(true);
        table.setDisable(true);
        status.setText("Ожидание ответа сервера…");
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return operation.call();
            }
        };
        task.setOnSucceeded(e -> {
            session.busyProperty().set(false);
            add.setDisable(false);
            table.setDisable(false);
            status.setText("");
            success.accept(task.getValue());
        });
        task.setOnFailed(e -> {
            session.busyProperty().set(false);
            add.setDisable(false);
            table.setDisable(false);
            Throwable ex = task.getException();
            app.updatePending();
            if (ex instanceof ServerException se && se.status() == 401) {
                table.getScene().getWindow().hide();
                try {
                    app.showLogin();
                } catch (Exception ignored) {
                    status.setText("Не удалось открыть окно входа.");
                }
            } else if (ex instanceof ServerException se)
                status.setText(se.status() == 403 ? "Недостаточно прав для операции." : se.getMessage());
            else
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
