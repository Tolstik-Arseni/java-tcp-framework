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
public class UserController {
    @FXML private TableView<JsonNode> table;
    @FXML private TextField search;
    @FXML private ComboBox<String> filter;
    private final javafx.collections.ObservableList<JsonNode> rows = FXCollections.observableArrayList();
    private final javafx.collections.transformation.FilteredList<JsonNode> filtered =
        new javafx.collections.transformation.FilteredList<>(rows);
    @FXML private TableColumn<JsonNode, String> name, login, role, active;
    @FXML private Button refresh, create, edit;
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
        filter.getItems().setAll("Все учётные записи", "Активна", "Заблокирована");
        filter.getSelectionModel().selectFirst();
        filter.valueProperty().addListener((o, a, b) -> applyFilter());
        name.setCellValueFactory(c -> text(c.getValue().path("fullName").asText()));
        login.setCellValueFactory(c -> text(c.getValue().path("login").asText()));
        role.setCellValueFactory(c -> text(UserFormController.roleName(c.getValue().path("role").asText())));
        active.setCellValueFactory(
            c -> text(c.getValue().path("active").asBoolean() ? "Активна" : "Заблокирована"));
        edit.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        load();
    }
    private SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }
    private void applyFilter() {
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        filtered.setPredicate(item
            -> (item.path("fullName").asText("").toLowerCase(java.util.Locale.ROOT).contains(query)
                   || item.path("login").asText("").toLowerCase(java.util.Locale.ROOT).contains(query))
                && (filter.getValue() == null || filter.getSelectionModel().getSelectedIndex() == 0
                    || filter.getValue().equals(
                        (item.path("active").asBoolean() ? "Активна" : "Заблокирована"))));
        status.setText("Показано: " + filtered.size());
    }
    @FXML
    private void load() {
        run(() -> service.users(), values -> {
            rows.clear();
            values.forEach(rows::add);
            applyFilter();
        });
    }
    @FXML
    private void create() {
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
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/user-form.fxml"));
            DialogPane pane = loader.load();
            UserFormController form = loader.getController();
            form.init(item);
            ButtonType ok = pane.getButtonTypes()
                                .stream()
                                .filter(x -> x.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                                .findFirst()
                                .orElseThrow();
            pane.lookupButton(ok).disableProperty().bind(form.invalid());
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            Dialog<ButtonType> d = new Dialog<>();
            d.setTitle(item == null ? "Новая учётная запись" : "Права сотрудника");
            d.setDialogPane(pane);
            d.initOwner(table.getScene().getWindow());
            FormSubmitter.show(d, ok, app, service, session, executor, () -> {
                Object request = item == null ? form.create() : form.change(item.path("version").asLong());
                String id = item == null ? null : item.path("id").asText();
                return () -> {
                    if (id == null)
                        service.createUser(request);
                    else
                        service.changeUser(id, request);
                    return null;
                };
            }, this::load);
            form.clearPassword();
        } catch (IOException e) {
            status.setText("Не удалось открыть форму сотрудника.");
        }
    }
    private <T> void run(Work<T> op, Consumer<T> success) {
        session.busyProperty().set(true);
        create.setDisable(true);
        refresh.setDisable(true);
        table.setDisable(true);
        status.setText("Ожидание ответа сервера…");
        Task<T> t = new Task<>() {
            protected T call() throws Exception {
                return op.call();
            }
        };
        t.setOnSucceeded(e -> {
            session.busyProperty().set(false);
            create.setDisable(false);
            refresh.setDisable(false);
            table.setDisable(false);
            status.setText("");
            success.accept(t.getValue());
        });
        t.setOnFailed(e -> {
            session.busyProperty().set(false);
            create.setDisable(false);
            refresh.setDisable(false);
            table.setDisable(false);
            Throwable ex = t.getException();
            app.updatePending();
            if (ex instanceof ServerException se && se.status() == 401) {
                try {
                    app.showLogin();
                } catch (Exception ignored) {
                    status.setText("Не удалось открыть окно входа.");
                }
            } else
                status.setText(ex instanceof ServerException se ? se.getMessage()
                                                                : "Нет связи с сервером. Обновите данные.");
        });
        executor.submit(t);
    }
    @FunctionalInterface
    private interface Work<T> {
        T call() throws Exception;
    }
}
