package crm.client.controller;

import com.fasterxml.jackson.databind.JsonNode;
import crm.client.ClientApplication;
import crm.client.model.Session;
import crm.client.network.ServerException;
import crm.client.service.CrmService;
import crm.common.dto.lead.CreateLeadRequest;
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

public class LeadController {
    @FXML private TableView<JsonNode> table;
    @FXML private TableColumn<JsonNode, String> organization, contact, state, owner, date;
    @FXML
    private Button refresh, create, contactAction, statusAction, assignAction, convertAction, historyAction,
        details, audit;
    @FXML private CheckBox unassigned;
    @FXML private TextField search;
    @FXML private ComboBox<String> statusFilter;
    private final javafx.collections.ObservableList<JsonNode> rows = FXCollections.observableArrayList();
    private final javafx.collections.transformation.FilteredList<JsonNode> filtered =
        new javafx.collections.transformation.FilteredList<>(rows);
    private final java.util.Map<String, String> staffNames = new java.util.HashMap<>();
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
        organization.setCellValueFactory(c -> text(c.getValue().path("organizationName").asText()));
        contact.setCellValueFactory(c -> text(c.getValue().path("contactName").asText()));
        state.setCellValueFactory(c -> text(statusName(c.getValue().path("status").asText())));
        owner.setCellValueFactory(c
            -> text(c.getValue().path("ownerId").isNull()
                    ? "Не назначен"
                    : staffNames.getOrDefault(
                          c.getValue().path("ownerId").asText(), "Сотрудник недоступен")));
        table.setItems(filtered);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        statusFilter.getItems().setAll(
            "Все состояния", "Новое", "Контакт установлен", "Квалифицировано", "Отклонено", "Конвертировано");
        statusFilter.getSelectionModel().selectFirst();
        search.textProperty().addListener((o, a, b) -> applyFilter());
        statusFilter.valueProperty().addListener((o, a, b) -> applyFilter());
        date.setCellValueFactory(c -> text(format(c.getValue().path("createdAt").asText())));
        boolean commercial = !"ADMIN".equals(session.user().role());
        for (Button button : new Button[] {create, contactAction, statusAction, convertAction}) {
            button.setVisible(commercial);
            button.setManaged(commercial);
        }
        details.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        boolean canAudit = "TEAM_LEAD".equals(session.user().role()) || "ADMIN".equals(session.user().role());
        audit.setVisible(canAudit);
        audit.setManaged(canAudit);
        audit.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        historyAction.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        boolean leader = "TEAM_LEAD".equals(session.user().role());
        assignAction.setVisible(leader);
        assignAction.setManaged(leader);
        unassigned.setVisible(leader);
        unassigned.setManaged(leader);
        assignAction.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        convertAction.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        contactAction.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        statusAction.disableProperty().bind(
            table.getSelectionModel().selectedItemProperty().isNull().or(table.disabledProperty()));
        load();
    }
    private SimpleStringProperty text(String value) {
        return new SimpleStringProperty(value);
    }
    private String format(String value) {
        try {
            return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
                .withZone(ZoneId.systemDefault())
                .format(Instant.parse(value));
        } catch (Exception e) {
            return "—";
        }
    }
    public static String statusName(String value) {
        return switch (value) {
            case "NEW" -> "Новое";
            case "CONTACTED" -> "Контакт установлен";
            case "QUALIFIED" -> "Квалифицировано";
            case "DISQUALIFIED" -> "Отклонено";
            case "CONVERTED" -> "Конвертировано";
            default -> "Неизвестно";
        };
    }
    private record LeadList(JsonNode leads, JsonNode staff) {}
    private void applyFilter() {
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        String selected = statusFilter.getValue();
        filtered.setPredicate(item -> {
            boolean matchesText =
                item.path("organizationName").asText().toLowerCase(java.util.Locale.ROOT).contains(query)
                || item.path("contactName").asText().toLowerCase(java.util.Locale.ROOT).contains(query);
            return matchesText
                && (selected == null || "Все состояния".equals(selected)
                    || selected.equals(statusName(item.path("status").asText())));
        });
        status.setText("Показано обращений: " + filtered.size());
    }
    @FXML
    private void load() {
        boolean onlyUnassigned = unassigned.isSelected();
        run(()
                -> new LeadList(onlyUnassigned ? service.unassignedLeads()
                                               : service.leads(!"MANAGER".equals(session.user().role())),
                    "ADMIN".equals(session.user().role()) ? service.users() : service.taskAssignees()),
            result -> {
                staffNames.clear();
                result.staff().forEach(
                    staff -> staffNames.put(staff.path("id").asText(), staff.path("fullName").asText()));
                rows.clear();
                result.leads().forEach(rows::add);
                table.refresh();
                applyFilter();
            });
    }
    @FXML
    private void create() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/lead-form.fxml"));
            DialogPane pane = loader.load();
            LeadFormController form = loader.getController();
            ButtonType accept = ok(pane);
            Button submit = (Button) pane.lookupButton(accept);
            submit.disableProperty().bind(form.invalid().or(session.busyProperty()));
            Dialog<ButtonType> window = dialog(pane, "Новое обращение");
            window.setOnCloseRequest(event -> {
                if (session.busyProperty().get())
                    event.consume();
            });
            submit.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
                event.consume();
                CreateLeadRequest request = form.value(false);
                submitLeadWork(form.errorLabel(), () -> service.leadMatches(request), matches -> {
                    if (matches.path("leads").isEmpty() && matches.path("customers").isEmpty()) {
                        createLeadFromForm(window, form, request);
                    } else {
                        chooseLeadMatch(window, form, matches, request);
                    }
                });
            });
            window.showAndWait();
        } catch (IOException e) {
            status.setText("Не удалось открыть форму обращения.");
        }
    }
    private void createLeadFromForm(
        Dialog<ButtonType> window, LeadFormController form, CreateLeadRequest request) {
        submitLeadWork(form.errorLabel(),
            ()
                -> {
                service.createLead(request);
                return null;
            },
            result -> {
                window.close();
                load();
            });
    }
    private void chooseLeadMatch(
        Dialog<ButtonType> owner, LeadFormController form, JsonNode matches, CreateLeadRequest request) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/lead-matches.fxml"));
            DialogPane pane = loader.load();
            LeadMatchesController choice = loader.getController();
            choice.setMatches(matches);
            ButtonType accept = ok(pane);
            ButtonType open = pane.getButtonTypes()
                                  .stream()
                                  .filter(t -> t.getButtonData() == ButtonBar.ButtonData.OTHER)
                                  .findFirst()
                                  .orElseThrow();
            pane.lookupButton(accept).disableProperty().bind(choice.confirmed().not());
            pane.lookupButton(open).disableProperty().bind(choice.selected().isNull());
            pane.getStylesheets().add(getClass().getResource("/crm/client/app.css").toExternalForm());
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle("Возможные совпадения");
            dialog.setDialogPane(pane);
            dialog.initOwner(owner.getDialogPane().getScene().getWindow());
            var answer = dialog.showAndWait();
            if (answer.filter(accept::equals).isPresent()) {
                createLeadFromForm(owner, form,
                    new CreateLeadRequest(request.organizationName(), request.contactName(), request.phone(),
                        request.email(), request.source(), request.need(), true));
            } else if (answer.filter(open::equals).isPresent()) {
                var selected = choice.match();
                submitLeadWork(form.errorLabel(),
                    ()
                        -> "lead".equals(selected.type()) ? service.lead(selected.id())
                                                            : service.customer(selected.id()),
                    value -> openMatch(selected.type(), value));
            }
        } catch (IOException e) {
            form.errorLabel().setText("Не удалось показать совпадения.");
        }
    }
    private <T> void submitLeadWork(Label errorLabel, Work<T> operation, Consumer<T> success) {
        if (session.busyProperty().get())
            return;
        if (service.hasPendingCommand()) {
            errorLabel.setText("Результат предыдущей команды не подтверждён. Закройте форму и повторите "
                + "команду в основном окне.");
            return;
        }
        session.busyProperty().set(true);
        errorLabel.setText("Ожидание ответа сервера…");
        Task<T> task = new Task<>() {
            protected T call() throws Exception {
                return operation.call();
            }
        };
        task.setOnSucceeded(event -> {
            session.busyProperty().set(false);
            errorLabel.setText("");
            success.accept(task.getValue());
        });
        task.setOnFailed(event -> {
            session.busyProperty().set(false);
            app.updatePending();
            Throwable error = task.getException();
            if (error instanceof ServerException se && se.status() == 401) {
                errorLabel.getScene().getWindow().hide();
                try {
                    app.showLogin();
                } catch (Exception ignored) {
                    status.setText("Не удалось открыть окно входа.");
                }
            } else if (service.hasPendingCommand()) {
                errorLabel.setText("Ответ не получен. Закройте форму и повторите команду в основном окне.");
            } else
                errorLabel.setText(error instanceof ServerException se
                        ? se.getMessage()
                        : "Нет связи с сервером. Проверьте соединение и повторите попытку.");
        });
        executor.submit(task);
    }
    private <T> void submitDialog(DialogPane pane, String title, ButtonType accept,
        java.util.function.Supplier<Work<T>> request, Consumer<T> success) {
        Dialog<ButtonType> window = dialog(pane, title);
        Button submit = (Button) pane.lookupButton(accept);
        Label error = (Label) pane.lookup("#formError");
        window.setOnCloseRequest(event -> {
            if (session.busyProperty().get())
                event.consume();
        });
        submit.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            event.consume();
            Work<T> operation = request.get();
            submitLeadWork(error, operation, value -> {
                window.close();
                success.accept(value);
            });
        });
        window.showAndWait();
    }
    @FXML
    private void audit() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        try {
            AuditController.show(app, service, session, executor, "Lead", item.path("id").asText(),
                table.getScene().getWindow());
        } catch (IOException e) {
            status.setText("Не удалось открыть историю изменений.");
        }
    }
    @FXML
    private void details() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item == null)
            return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/lead-detail.fxml"));
            DialogPane pane = loader.load();
            LeadDetailController card = loader.getController();
            card.init(item);
            String ownerName = item.path("ownerId").isNull() || item.path("ownerId").isMissingNode()
                ? "Не назначен"
                : staffNames.getOrDefault(item.path("ownerId").asText(), "Сотрудник недоступен");
            card.actions(ownerName, session.user().role(), this::history, this::assign, this::recordContact,
                this::changeStatus, this::convert);
            dialog(pane, "Обращение").showAndWait();
        } catch (IOException e) {
            status.setText("Не удалось открыть обращение.");
        }
    }
    @FXML
    private void history() {
        JsonNode item = table.getSelectionModel().getSelectedItem();
        if (item != null)
            showHistory("lead", item.path("id").asText(), null, false, table.getScene().getWindow());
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
    private void assign() {
        JsonNode lead = table.getSelectionModel().getSelectedItem();
        if (lead == null)
            return;
        run(() -> service.managers(), managers -> {
            try {
                FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/lead-assign.fxml"));
                DialogPane pane = loader.load();
                LeadAssignController form = loader.getController();
                form.setManagers(managers);
                ButtonType accept = ok(pane);
                pane.lookupButton(accept).disableProperty().bind(form.selected().isNull());
                submitDialog(pane, "Назначить менеджера", accept, () -> {
                    String manager = form.managerId(), reason = form.reason();
                    return () -> {
                        service.assignLead(
                            lead.path("id").asText(), lead.path("version").asLong(), manager, reason);
                        return null;
                    };
                }, result -> load());
            } catch (IOException e) {
                status.setText("Не удалось открыть форму назначения.");
            }
        });
    }
    private record ConversionOptions(JsonNode candidates, java.util.Map<String, JsonNode> contacts) {}
    @FXML
    private void convert() {
        JsonNode lead = table.getSelectionModel().getSelectedItem();
        if (lead == null)
            return;
        run(
            ()
                -> {
                JsonNode candidates = service.conversionCandidates(lead.path("id").asText());
                var available = new com.fasterxml.jackson.databind.ObjectMapper().createArrayNode();
                var ids = new java.util.HashSet<String>();
                for (JsonNode candidate : candidates)
                    if (ids.add(candidate.path("id").asText()))
                        available.add(candidate);
                for (JsonNode customer : service.customers(false))
                    if (ids.add(customer.path("id").asText()))
                        available.add(customer);
                var contacts = new java.util.HashMap<String, JsonNode>();
                for (JsonNode candidate : available)
                    if (!candidate.path("archived").asBoolean()) {
                        String id = candidate.path("id").asText();
                        try {
                            contacts.put(id, service.customerContacts(id));
                        } catch (ServerException e) {
                            if (e.status() != 403)
                                throw e;
                        }
                    }
                return new ConversionOptions(available, contacts);
            },
            options -> {
                try {
                    FXMLLoader loader =
                        new FXMLLoader(getClass().getResource("/crm/client/lead-convert.fxml"));
                    DialogPane pane = loader.load();
                    LeadConvertController form = loader.getController();
                    form.init(options.candidates(), options.contacts());
                    ButtonType accept = ok(pane);
                    pane.lookupButton(accept).disableProperty().bind(form.invalid());
                    submitDialog(pane, "Конверсия обращения", accept,
                        ()
                            -> {
                            String customer = form.customerId(), contact = form.contactId(),
                                   title = form.title();
                            boolean confirmed = form.confirmNew();
                            return ()
                                       -> service.convertLead(lead.path("id").asText(),
                                           lead.path("version").asLong(), customer, contact, title,
                                           confirmed);
                        },
                        result -> {
                            String dealId = result.path("dealId").asText("");
                            javafx.application.Platform.runLater(() -> {
                                if (!dealId.isBlank()) {
                                    try {
                                        DealController.showDeal(app, service, session, executor, dealId,
                                            table.getScene().getWindow());
                                    } catch (IOException e) {
                                        status.setText(
                                            "Сделка создана, но карточку открыть не удалось. Найдите "
                                            + "её в разделе сделок.");
                                    }
                                }
                                if (session.token() != null)
                                    load();
                            });
                        });
                } catch (IOException e) {
                    status.setText("Не удалось открыть форму конверсии.");
                }
            });
    }
    @FXML
    private void recordContact() {
        JsonNode lead = table.getSelectionModel().getSelectedItem();
        if (lead == null)
            return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/lead-contact.fxml"));
            DialogPane pane = loader.load();
            LeadContactController form = loader.getController();
            ButtonType accept = ok(pane);
            pane.lookupButton(accept).disableProperty().bind(form.invalid());
            submitDialog(pane, "Записать контакт", accept, () -> {
                String type = form.type(), description = form.description(), result = form.result();
                boolean established = form.established();
                return () -> {
                    service.recordLeadContact(lead.path("id").asText(), lead.path("version").asLong(), type,
                        description, result, established);
                    return null;
                };
            }, resultValue -> load());
        } catch (IOException e) {
            status.setText("Не удалось открыть форму контакта.");
        }
    }
    @FXML
    private void changeStatus() {
        JsonNode lead = table.getSelectionModel().getSelectedItem();
        if (lead == null)
            return;
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/crm/client/lead-status.fxml"));
            DialogPane pane = loader.load();
            LeadStatusController form = loader.getController();
            ButtonType accept = ok(pane);
            pane.lookupButton(accept).disableProperty().bind(form.selected().isNull());
            submitDialog(pane, "Изменить состояние", accept, () -> {
                String next = form.next(), reason = form.reason();
                boolean need = form.need(), interest = form.interest();
                return () -> {
                    service.changeLeadStatus(lead.path("id").asText(), lead.path("version").asLong(), next,
                        reason, need, interest);
                    return null;
                };
            }, result -> load());
        } catch (IOException e) {
            status.setText("Не удалось открыть форму состояния.");
        }
    }
    private void openMatch(String type, JsonNode value) {
        try {
            boolean lead = "lead".equals(type);
            FXMLLoader loader = new FXMLLoader(getClass().getResource(
                lead ? "/crm/client/lead-detail.fxml" : "/crm/client/customer-detail.fxml"));
            DialogPane pane = loader.load();
            if (lead)
                ((LeadDetailController) loader.getController()).init(value);
            else
                ((CustomerDetailController) loader.getController()).init(value);
            dialog(pane, lead ? "Обращение" : "Клиент").showAndWait();
        } catch (IOException e) {
            status.setText("Не удалось открыть найденную запись.");
        }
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
    private <T> void run(Work<T> operation, Consumer<T> success) {
        session.busyProperty().set(true);
        unassigned.setDisable(true);
        refresh.setDisable(true);
        create.setDisable(true);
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
            unassigned.setDisable(false);
            refresh.setDisable(false);
            create.setDisable(false);
            table.setDisable(false);
            status.setText("");
            success.accept(task.getValue());
        });
        task.setOnFailed(e -> {
            session.busyProperty().set(false);
            unassigned.setDisable(false);
            refresh.setDisable(false);
            create.setDisable(false);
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
