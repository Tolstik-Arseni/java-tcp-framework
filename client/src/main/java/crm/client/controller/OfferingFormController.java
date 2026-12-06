package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import crm.common.dto.offering.OfferingRequest;
import java.math.BigDecimal;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class OfferingFormController {
    @FXML private TextField name, price;
    @FXML private TextArea description;
    @FXML private CheckBox active;
    public void init(JsonNode x) {
        if (x == null) {
            active.setSelected(true);
            return;
        }
        name.setText(x.path("name").asText(""));
        description.setText(x.path("description").asText(""));
        price.setText(x.path("basePrice").asText());
        active.setSelected(x.path("active").asBoolean());
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(() -> {
            try {
                return name.getText().isBlank()
                    || new BigDecimal(price.getText().replace(',', '.')).signum() < 0;
            } catch (Exception e) {
                return true;
            }
        }, name.textProperty(), price.textProperty());
    }
    public OfferingRequest value(Long version) {
        return new OfferingRequest(name.getText().trim(), description.getText().trim(),
            new BigDecimal(price.getText().replace(',', '.')), active.isSelected(), version);
    }
}
