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

public class DealDetailController {
    @FXML private Label title, stage, amount, status, customer, finalDetails;
    @FXML private TableView<JsonNode> items;
    @FXML private TableColumn<JsonNode, String> serviceName, quantity, price, total;
    @FXML private Button add, revise, remove, details, owner, audit, changeStage, refresh;
    private ClientApplication app;
    private CrmService service;
    private Session session;
    private ExecutorService executor;
    private String id;
    private JsonNode current;
    public void init(
        ClientApplication app, CrmService service, Session session, ExecutorService executor, String id) {
        this.app = app;
        this.service = service;
        this.session = session;
        this.executor = executor;
        this.id = id;
        serviceName.setCellValueFactory(c -> text(c.getValue().path("serviceName").asText()));
        quantity.setCellValueFactory(c -> text(c.getValue().path("quantity").asText()));
        price.setCellValueFactory(c -> text(c.getValue().path("agreedPrice").asText()));
        total.setCellValueFactory(c -> text(c.getValue().path("amount").asText()));
        boolean writable = !"ADMIN".equals(session.user().role());
        for (Button b : new Button[] {add, revise, remove, details, changeStage}) {
            b.setVisible(writable);
            b.setManaged(writable);
        }
        boolean canAudit = "TEAM_LEAD".equals(session.user().role()) || "ADMIN".equals(session.user().role());
        audit.setVisible(canAudit);
        audit.setManaged(canAudit);
        audit.disableProperty().bind(session.busyProperty());
        boolean leader = "TEAM_LEAD".equals(session.user().role());
        owner.setVisible(leader);
        owner.setManaged(leader);
        details.disableProperty().bind(session.busyProperty());
        owner.disableProperty().bind(session.busyProperty());
        revise.disableProperty().bind(
            items.getSelectionModel().selectedItemProperty().isNull().or(items.disabledProperty()));
        remove.disableProperty().bind(
            items.getSelectionModel().selectedItemProperty().isNull().or(items.disabledProperty()));
        load();
    }
    private record DealData(JsonNode deal, JsonNode customer) {}
    private SimpleStringProperty text(String s) {
        return new SimpleStringProperty(s);
    }
    @FXML
    private void load() {
        run(
            ()
                -> {
                JsonNode deal = service.deal(id);
                return new DealData(deal, service.customer(deal.path("customerId").asText()));
            },
            data -> {
                JsonNode value = data.deal();
                customer.setText("Клиент: " + data.customer().path("name").asText("—"));
                String result =
                    value.path("finalAmount").isNull() || value.path("finalAmount").isMissingNode()
                    ? ""
                    : "Итоговая сумма: " + value.path("finalAmount").asText() + " BYN";
                String closed = value.path("closedAt").asText("");
                if (!closed.isEmpty()) {
                    try {
                        closed = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                                     .withZone(java.time.ZoneId.systemDefault())
                                     .format(java.time.Instant.parse(closed));
                    } catch (java.time.DateTimeException ignored) {
                        closed = "—";
                    }
                    result += (result.isEmpty() ? "" : "    ") + "Завершена: " + closed;
                }
                String reason = value.path("lossReason").asText("");
                if (!reason.isBlank())
                    result += (result.isEmpty() ? "" : "    ") + "Причина отказа: " + reason;
                finalDetails.setText(result);
                finalDetails.setManaged(!result.isEmpty());
                finalDetails.setVisible(!result.isEmpty());
                current = value;
                title.setText(value.path("title").asText());
                stage.setText("Этап: " + DealController.stageName(value.path("stage").asText()));
                amount.setText("Стоимость предложения: " + value.path("proposalAmount").asText("0") + " BYN");
                var rows = FXCollections.<JsonNode>observableArrayList();
                value.path("items").forEach(rows::add);
                items.setItems(rows);
                status.setText("");
            });
    }
    @FXML
    private void add() {
        if (current == null)
            return;
        run(() -> service.offerings(), values -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/deal-item-add.fxml"));
                DialogPane pane = loader.load();
                DealItemAddController form = loader.getController();
                form.init(values);
                ButtonType ok = ok(pane);
                pane.lookupButton(ok).disableProperty().bind(form.invalid());
                FormSubmitter.show(
                    dialog(pane, "Добавить услугу"), ok, app, service, session, executor, () -> {
                        String offering = form.id(), reason = form.reason();
                        var quantity = form.quantity();
                        long version = current.path("version").asLong();
                        return () -> {
                            service.addItem(id, version, offering, quantity, reason);
                            return null;
                        };
                    }, this::load);
            } catch (IOException e) {
                status.setText("Не удалось открыть форму услуги.");
            }
        });
    }
    @FXML
    private void details() {
        if (current == null)
            return;
        run(() -> service.customerContacts(current.path("customerId").asText()), contacts -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/deal-form.fxml"));
                DialogPane pane = loader.load();
                DealFormController form = loader.getController();
                form.init(current, contacts);
                ButtonType ok = ok(pane);
                pane.lookupButton(ok).disableProperty().bind(form.invalid());
                FormSubmitter.show(
                    dialog(pane, "Изменить сделку"), ok, app, service, session, executor, () -> {
                        String title = form.title(), contact = form.contactId(), planned = form.planned();
                        long version = current.path("version").asLong();
                        return () -> {
                            service.updateDeal(id, version, title, contact, planned);
                            return null;
                        };
                    }, this::load);
            } catch (IOException e) {
                status.setText("Не удалось открыть карточку сделки.");
            }
        });
    }
    @FXML
    private void owner() {
        if (current == null)
            return;
        run(() -> service.managers(), values -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/lead-assign.fxml"));
                DialogPane pane = loader.load();
                LeadAssignController form = loader.getController();
                form.setManagers(values);
                form.hideReason();
                ButtonType ok = ok(pane);
                pane.lookupButton(ok).disableProperty().bind(form.selected().isNull());
                FormSubmitter.show(
                    dialog(pane, "Назначить менеджера"), ok, app, service, session, executor, () -> {
                        String ownerId = form.managerId();
                        long version = current.path("version").asLong();
                        return () -> {
                            service.reassignDeal(id, version, ownerId);
                            return null;
                        };
                    }, this::load);
            } catch (IOException e) {
                status.setText("Не удалось открыть форму назначения.");
            }
        });
    }
    @FXML
    private void audit() {
        if (current == null)
            return;
        try {
            AuditController.show(app, service, session, executor, "Deal", id, items.getScene().getWindow());
        } catch (IOException e) {
            status.setText("Не удалось открыть историю изменений.");
        }
    }
    @FXML
    private void history() {
        if (current != null)
            showHistory("deals", id, current.path("proposalRevision").asLong(),
                !"ADMIN".equals(session.user().role()), items.getScene().getWindow());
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
    private void revise() {
        JsonNode item = items.getSelectionModel().getSelectedItem();
        if (item == null || current == null)
            return;
        run(() -> service.offerings(), options -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/deal-item-edit.fxml"));
                DialogPane pane = loader.load();
                DealItemEditController form = loader.getController();
                form.init(item, options);
                ButtonType accept = ok(pane);
                pane.lookupButton(accept).disableProperty().bind(form.invalid());
                FormSubmitter.show(
                    dialog(pane, "Изменить позицию"), accept, app, service, session, executor, () -> {
                        var quantity = form.quantity();
                        var price = form.price();
                        String priceReason = form.priceReason(), reason = form.proposalReason(),
                               serviceId = form.serviceId();
                        int position = item.path("positionNo").asInt();
                        long version = current.path("version").asLong();
                        return () -> {
                            service.reviseItem(
                                id, version, position, quantity, price, priceReason, reason, serviceId);
                            return null;
                        };
                    }, this::load);
            } catch (IOException e) {
                status.setText("Не удалось открыть позицию.");
            }
        });
    }
    @FXML
    private void remove() {
        JsonNode item = items.getSelectionModel().getSelectedItem();
        if (item == null || current == null)
            return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/task-result.fxml"));
            DialogPane pane = loader.load();
            TaskResultController form = loader.getController();
            form.setLabel("Причина удаления позиции (при необходимости)");
            ButtonType ok = ok(pane);
            FormSubmitter.show(dialog(pane, "Удалить позицию"), ok, app, service, session, executor, () -> {
                String reason = form.value();
                int position = item.path("positionNo").asInt();
                long version = current.path("version").asLong();
                return () -> {
                    service.removeItem(id, version, position, reason);
                    return null;
                };
            }, this::load);
        } catch (IOException e) {
            status.setText("Не удалось открыть форму удаления.");
        }
    }
    @FXML
    private void changeStage() {
        if (current == null)
            return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/deal-stage.fxml"));
            DialogPane pane = loader.load();
            DealStageController form = loader.getController();
            ButtonType ok = ok(pane);
            pane.lookupButton(ok).disableProperty().bind(form.selected().isNull());
            FormSubmitter.show(dialog(pane, "Изменить этап"), ok, app, service, session, executor, () -> {
                String next = form.stage(), reason = form.reason();
                long version = current.path("version").asLong(),
                     revision = current.path("proposalRevision").asLong();
                return () -> {
                    service.changeDealStage(id, version, revision, next, reason);
                    return null;
                };
            }, this::load);
        } catch (IOException e) {
            status.setText("Не удалось открыть форму этапа.");
        }
    }
    private ButtonType ok(DialogPane p) {
        return p.getButtonTypes()
            .stream()
            .filter(x -> x.getButtonData() == ButtonBar.ButtonData.OK_DONE)
            .findFirst()
            .orElseThrow();
    }
    private Dialog<ButtonType> dialog(DialogPane p, String title) {
        p.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle(title);
        d.setDialogPane(p);
        d.initOwner(items.getScene().getWindow());
        return d;
    }
    private <T> void run(Work<T> op, Consumer<T> success) {
        session.busyProperty().set(true);
        add.setDisable(true);
        changeStage.setDisable(true);
        refresh.setDisable(true);
        items.setDisable(true);
        status.setText("Ожидание ответа сервера…");
        Task<T> t = new Task<>() {
            protected T call() throws Exception {
                return op.call();
            }
        };
        t.setOnSucceeded(e -> {
            session.busyProperty().set(false);
            add.setDisable(false);
            changeStage.setDisable(false);
            refresh.setDisable(false);
            items.setDisable(false);
            status.setText("");
            success.accept(t.getValue());
        });
        t.setOnFailed(e -> {
            session.busyProperty().set(false);
            add.setDisable(false);
            changeStage.setDisable(false);
            refresh.setDisable(false);
            items.setDisable(false);
            Throwable ex = t.getException();
            app.updatePending();
            if (ex instanceof ServerException se && se.status() == 401) {
                items.getScene().getWindow().hide();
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
