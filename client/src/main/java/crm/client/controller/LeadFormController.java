package crm.client.controller;

import crm.common.dto.lead.CreateLeadRequest;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class LeadFormController {
    @FXML private TextField organization, contact, phone, email;
    @FXML private TextArea need;
    @FXML private ComboBox<String> source;
    @FXML private Label formError;
    public Label errorLabel() {
        return formError;
    }
    @FXML
    private void initialize() {
        source.getItems().setAll("Телефон", "Электронная почта", "Сайт", "Рекомендация", "Личный контакт");
    }
    public BooleanBinding invalid() {
        return Bindings.createBooleanBinding(()
                                                 -> organization.getText().isBlank()
                || contact.getText().isBlank() || phone.getText().isBlank() && email.getText().isBlank()
                || source.getValue() == null || need.getText().isBlank(),
            organization.textProperty(), contact.textProperty(), phone.textProperty(), email.textProperty(),
            source.valueProperty(), need.textProperty());
    }
    public CreateLeadRequest value(boolean confirmed) {
        return new CreateLeadRequest(organization.getText().trim(), contact.getText().trim(),
            phone.getText().trim(), email.getText().trim(), source.getValue(), need.getText().trim(),
            confirmed);
    }
}
