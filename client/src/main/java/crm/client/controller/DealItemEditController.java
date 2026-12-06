package crm.client.controller;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import javafx.fxml.FXML;
import javafx.scene.control.*;
public class DealItemEditController {
    @FXML private TextField quantity, price;
    @FXML private ComboBox<Choice> offering;
    public record Choice(String id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
    @FXML private TextArea priceReason, proposalReason;
    public void init(JsonNode item, JsonNode options) {
        offering.getItems().add(
            new Choice(null, "Оставить текущую услугу: " + item.path("serviceName").asText()));
        options.forEach(
            x -> offering.getItems().add(new Choice(x.path("id").asText(), x.path("name").asText())));
        offering.getSelectionModel().selectFirst();
        quantity.setText(item.path("quantity").asText());
        price.setText(item.path("agreedPrice").asText());
    }
    public javafx.beans.binding.BooleanBinding invalid() {
        return javafx.beans.binding.Bindings.createBooleanBinding(() -> {
            try {
                return quantity().signum() <= 0 || price().signum() < 0;
            } catch (NumberFormatException e) {
                return true;
            }
        }, quantity.textProperty(), price.textProperty());
    }
    public BigDecimal quantity() {
        return new BigDecimal(quantity.getText().replace(',', '.'));
    }
    public BigDecimal price() {
        return new BigDecimal(price.getText().replace(',', '.'));
    }
    public String serviceId() {
        return offering.getValue().id();
    }
    public String priceReason() {
        return priceReason.getText().trim();
    }
    public String proposalReason() {
        return proposalReason.getText().trim();
    }
}
