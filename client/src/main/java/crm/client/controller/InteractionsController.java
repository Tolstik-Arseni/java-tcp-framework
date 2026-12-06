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
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;

public class InteractionsController {
    @FXML private TableView<JsonNode> table;
    @FXML private TableColumn<JsonNode, String> date, typeColumn, outcome, description, result;
    @FXML private Button add;
    @FXML private Label status;
    private ClientApplication app;
    private CrmService service;
    private Session session;
    private ExecutorService executor;
    private String type, id;
    private Long revision;
    public void init(ClientApplication app, CrmService service, Session session, ExecutorService executor,
        String type, String id, Long revision, boolean editable) {
        this.app = app;
        this.service = service;
        this.session = session;
        this.executor = executor;
        this.type = type;
        this.id = id;
        this.revision = revision;
        date.setCellValueFactory(c -> text(format(c.getValue().path("occurredAt").asText())));
        typeColumn.setCellValueFactory(c -> text(typeName(c.getValue().path("type").asText())));
        outcome.setCellValueFactory(c -> text(outcomeName(c.getValue().path("outcome").asText())));
        description.setCellValueFactory(c -> text(c.getValue().path("description").asText()));
        result.setCellValueFactory(c -> text(c.getValue().path("result").asText("")));
        add.setVisible(editable);
        add.setManaged(editable);
        load();
    }
    private SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }
    private String format(String s) {
        try {
            return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(Instant.parse(s));
        } catch (Exception e) {
            return "—";
        }
    }
    private String outcomeName(String s) {
        return switch (s) {
            case "CONTACT_ESTABLISHED" -> "Контакт установлен";
            case "PROPOSAL_PRESENTED" -> "Предложение представлено";
            case "NEGOTIATION_STARTED" -> "Начало переговоров";
            case "CLIENT_ACCEPTED_TERMS" -> "Условия приняты";
            default -> "Другое";
        };
    }
    private String typeName(String s) {
        return switch (s) {
            case "CALL" -> "Звонок";
            case "EMAIL" -> "Письмо";
            case "MEETING" -> "Встреча";
            case "NOTE" -> "Заметка";
            default -> "Неизвестно";
        };
    }
    private void load() {
        run(() -> service.interactionHistory(type, id), values -> {
            var rows = FXCollections.<JsonNode>observableArrayList();
            values.forEach(rows::add);
            table.setItems(rows);
            status.setText("Записей: " + rows.size());
        });
    }
    @FXML
    private void add() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/interaction-form.fxml"));
            DialogPane pane = loader.load();
            InteractionFormController form = loader.getController();
            form.init("deals".equals(type));
            ButtonType ok = pane.getButtonTypes()
                                .stream()
                                .filter(x -> x.getButtonData() == ButtonBar.ButtonData.OK_DONE)
                                .findFirst()
                                .orElseThrow();
            pane.lookupButton(ok).disableProperty().bind(form.invalid());
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            Dialog<ButtonType> d = new Dialog<>();
            d.setTitle("Взаимодействие");
            d.setDialogPane(pane);
            d.initOwner(table.getScene().getWindow());
            FormSubmitter.show(d, ok, app, service, session, executor, () -> {
                String kind = form.type(), outcome = form.outcome(), description = form.description(),
                       result = form.result();
                return () -> {
                    service.addInteraction(type, id, kind, outcome, description, result, revision);
                    return null;
                };
            }, this::load);
        } catch (IOException e) {
            status.setText("Не удалось открыть форму взаимодействия.");
        }
    }
    private <T> void run(Work<T> op, Consumer<T> success) {
        session.busyProperty().set(true);
        add.setDisable(true);
        table.setDisable(true);
        status.setText("Ожидание ответа сервера…");
        Task<T> t = new Task<>() {
            protected T call() throws Exception {
                return op.call();
            }
        };
        t.setOnSucceeded(e -> {
            session.busyProperty().set(false);
            add.setDisable(false);
            table.setDisable(false);
            status.setText("");
            success.accept(t.getValue());
        });
        t.setOnFailed(e -> {
            session.busyProperty().set(false);
            add.setDisable(false);
            table.setDisable(false);
            Throwable ex = t.getException();
            app.updatePending();
            if (ex instanceof ServerException se && se.status() == 401) {
                javafx.stage.Window window = table.getScene().getWindow();
                while (window instanceof javafx.stage.Stage stage && stage.getOwner() != null) {
                    javafx.stage.Window owner = stage.getOwner();
                    stage.hide();
                    window = owner;
                }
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
