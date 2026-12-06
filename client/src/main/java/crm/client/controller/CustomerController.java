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

public class CustomerController {
    @FXML private TableView<JsonNode> table;
    @FXML private TextField search;
    private final javafx.collections.ObservableList<JsonNode> rows = FXCollections.observableArrayList();
    private final javafx.collections.transformation.FilteredList<JsonNode> filtered =
        new javafx.collections.transformation.FilteredList<>(rows);
    @FXML private TableColumn<JsonNode, String> name, industry, domain;
    @FXML private Button refresh, contacts, history, audit, edit, archiveAction;
    @FXML private CheckBox archive;
    @FXML private Label status;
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
        name.setCellValueFactory(c -> text(c.getValue().path("name")));
        industry.setCellValueFactory(c -> text(c.getValue().path("industry")));
        domain.setCellValueFactory(c -> text(c.getValue().path("domain")));
        boolean canAudit = "TEAM_LEAD".equals(session.user().role()) || "ADMIN".equals(session.user().role());
        audit.setVisible(canAudit);
        audit.setManaged(canAudit);
        audit.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        history.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        contacts.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        boolean commercial = !"ADMIN".equals(session.user().role());
        for (Button button : new Button[] {edit, archiveAction}) {
            button.setVisible(commercial);
            button.setManaged(commercial);
            button.disableProperty().bind(
                table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        }
        archive.selectedProperty().addListener(
            (o, old, selected) -> archiveAction.setText(selected ? "Восстановить" : "В архив"));
        load();
    }
    private SimpleStringProperty text(JsonNode value) {
        return new SimpleStringProperty(value.isNull() || value.isMissingNode() ? "—" : value.asText());
    }
    private void applyFilter() {
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        filtered.setPredicate(item
            -> item.path("name").asText("").toLowerCase(java.util.Locale.ROOT).contains(query)
                || item.path("industry").asText("").toLowerCase(java.util.Locale.ROOT).contains(query)
                || item.path("domain").asText("").toLowerCase(java.util.Locale.ROOT).contains(query));
        status.setText("Показано: " + filtered.size());
    }
    @FXML
    private void load() {
        boolean archived = archive.isSelected();
        run(() -> service.customers(archived), result -> {
            rows.clear();
            result.forEach(rows::add);
            applyFilter();
        });
    }
    @FXML
    private void audit() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        try {
            AuditController.show(app, service, session, executor, "Customer", item.path("id").asText(),
                table.getScene().getWindow());
        } catch (IOException e) {
            status.setText("Не удалось открыть историю изменений.");
        }
    }
    @FXML
    private void history() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item != null)
            showHistory("customers", item.path("id").asText(), null,
                !archive.isSelected() && !"ADMIN".equals(session.user().role()),
                table.getScene().getWindow());
    }
    private void showHistory(
        String type, String id, Long revision, boolean editable, javafx.stage.Window owner) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/interactions.fxml"));
            DialogPane pane = loader.load();
            InteractionsController controller = loader.getController();
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("История взаимодействий");
            dialog.setDialogPane(pane);
            dialog.initOwner(owner);
            pane.lookupButton(pane.getButtonTypes().getFirst())
                .disableProperty()
                .bind(session.busyProperty());
            dialog.setOnCloseRequest(event -> {
                if (session.busyProperty().get())
                    event.consume();
            });
            controller.init(app, service, session, executor, type, id, revision, editable);
            dialog.showAndWait();
        } catch (IOException e) {
            status.setText("Не удалось открыть историю.");
        }
    }
    @FXML
    private void contacts() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/contacts.fxml"));
            DialogPane pane = loader.load();
            ContactsController controller = loader.getController();
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Контактные лица — " + item.path("name").asText());
            dialog.setDialogPane(pane);
            dialog.initOwner(table.getScene().getWindow());
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            ButtonType close = pane.getButtonTypes().getFirst();
            pane.lookupButton(close).disableProperty().bind(session.busyProperty());
            dialog.setOnCloseRequest(event -> {
                if (session.busyProperty().get())
                    event.consume();
            });
            controller.init(app, service, session, executor, item.path("id").asText(),
                !archive.isSelected() && !"ADMIN".equals(session.user().role()));
            dialog.showAndWait();
        } catch (IOException e) {
            status.setText("Не удалось открыть список контактных лиц.");
        }
    }
    @FXML
    private void edit() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        if (archive.isSelected()) {
            status.setText("Восстановите клиента перед изменением карточки.");
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/customer-form.fxml"));
            DialogPane pane = loader.load();
            CustomerFormController form = loader.getController();
            form.init(item);
            ButtonType accept = pane.getButtonTypes()
                                    .stream()
                                    .filter(t -> t.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                                    .findFirst()
                                    .orElseThrow();
            pane.lookupButton(accept).disableProperty().bind(form.invalid());
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Карточка клиента");
            dialog.setDialogPane(pane);
            dialog.initOwner(table.getScene().getWindow());
            FormSubmitter.show(dialog, accept, app, service, session, executor, () -> {
                String nameValue = form.name(), industryValue = form.industry(), domainValue = form.domain();
                return () -> {
                    service.updateCustomer(item.path("id").asText(), item.path("version").asLong(), nameValue,
                        industryValue, domainValue);
                    return null;
                };
            }, this::load);
        } catch (IOException e) {
            status.setText("Не удалось открыть карточку клиента.");
        }
    }
    @FXML
    private void archive() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        boolean restore = archive.isSelected();
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/confirm.fxml"));
            DialogPane pane = loader.load();
            ((ConfirmController) loader.getController())
                .setMessage((restore ? "Восстановить клиента «" : "Архивировать клиента «")
                    + item.path("name").asText() + "»?");
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            Dialog<ButtonType> confirmation = new Dialog<>();
            confirmation.setTitle(restore ? "Восстановление клиента" : "Архивирование клиента");
            confirmation.setDialogPane(pane);
            confirmation.initOwner(table.getScene().getWindow());
            ButtonType accept = pane.getButtonTypes()
                                    .stream()
                                    .filter(t -> t.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                                    .findFirst()
                                    .orElseThrow();
            if (confirmation.showAndWait().filter(accept::equals).isEmpty())
                return;
        } catch (IOException e) {
            status.setText("Не удалось открыть подтверждение.");
            return;
        }
        run(() -> {
            service.changeArchive(item.path("id").asText(), item.path("version").asLong(), restore);
            return null;
        }, result -> load());
    }
    private <T> void run(Work<T> operation, Consumer<T> success) {
        session.busyProperty().set(true);
        refresh.setDisable(true);
        archive.setDisable(true);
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
            refresh.setDisable(false);
            archive.setDisable(false);
            table.setDisable(false);
            status.setText("");
            success.accept(task.getValue());
        });
        task.setOnFailed(e -> {
            session.busyProperty().set(false);
            refresh.setDisable(false);
            archive.setDisable(false);
            table.setDisable(false);
            Throwable ex = task.getException();
            app.updatePending();
            if (ex instanceof ServerException se && se.status() == 401) {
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
