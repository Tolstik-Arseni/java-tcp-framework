package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.util.StringConverter;
public class DealItemAddController {
    @FXML private ComboBox<JsonNode> offering;
    @FXML private TextField quantity;
    @FXML private TextArea reason;
    public void init(JsonNode values) {
        offering.setConverter(new StringConverter<>() {
            public String toString(JsonNode x) {
                return x == null ? ""
                                 : x.path("name").asText() + " — " + x.path("basePrice").asText() + " BYN";
            }
            public JsonNode fromString(String s) {
                return null;
            }
        });
        values.forEach(offering.getItems()::add);
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(() -> {
            try {
                return offering.getValue() == null
                    || new BigDecimal(quantity.getText().replace(',', '.')).signum() <= 0;
            } catch (NumberFormatException e) {
                return true;
            }
        }, offering.valueProperty(), quantity.textProperty());
    }
    public String id() {
        return offering.getValue().path("id").asText();
    }
    public BigDecimal quantity() {
        return new BigDecimal(quantity.getText().replace(',', '.'));
    }
    public String reason() {
        return reason.getText().trim();
    }
}
