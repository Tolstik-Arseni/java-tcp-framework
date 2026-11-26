package crm.server.deal;

import crm.server.auth.User;
import crm.server.auth.UserRole;
import crm.server.customer.Customer;
import crm.server.customer.ContactPerson;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DealItemTest {
    private final User owner = User.builder().login("manager").passwordHash("hash")
            .fullName("Менеджер").role(UserRole.MANAGER).active(true).build();
    private final Customer customer = Customer.builder().owner(owner).name("Компания").build();
    private final Deal deal = Deal.builder()
            .customer(customer)
            .owner(owner)
            .title("Разработка системы")
            .build();

    @Test
    void usesCatalogPriceAndMultipliesItByQuantity() {
        DealItem item = new DealItem(deal, 1, offering(true, "19.95"), new BigDecimal("2.50"));

        assertEquals(0, new BigDecimal("19.95").compareTo(item.getAgreedPrice()));
        assertEquals(new BigDecimal("49.87"), item.getAmount());
        assertEquals(DealStage.DISCOVERY, deal.getStage());
    }

    @Test
    void totalIsSumOfAmountsRoundedDownForTheCustomer() {
        DealItem first = new DealItem(deal, 1, offering(true, "19.95"), new BigDecimal("2.50"));
        DealItem second = new DealItem(deal, 2, offering(true, "0.01"), new BigDecimal("0.50"));

        assertEquals(new BigDecimal("49.87"), deal.calculateTotal(List.of(first, second)));
    }

    @Test
    void doesNotCountItemsFromAnotherDeal() {
        Deal other = Deal.builder().customer(customer).owner(owner).title("Другая").build();
        DealItem item = new DealItem(other, 1, offering(true, "10.00"), BigDecimal.ONE);

        assertThrows(IllegalArgumentException.class, () -> deal.calculateTotal(List.of(item)));
    }

    @Test
    void rejectsContactFromAnotherCustomer() {
        Customer anotherCustomer = Customer.builder().owner(owner).name("Другая компания").build();
        ContactPerson contact = ContactPerson.builder().customer(anotherCustomer).fullName("Представитель").build();

        assertThrows(IllegalArgumentException.class,
                () -> Deal.builder().customer(customer).owner(owner).contact(contact).title("Сделка").build());
    }

    @Test
    void rejectsInactiveServiceAndInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new DealItem(deal, 1, offering(false, "10.00"), BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> new DealItem(deal, 1, offering(true, "10.00"), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> new DealItem(deal, 1, offering(true, "-0.01"), BigDecimal.ONE));
    }

    @Test
    void requiresReasonWhenChangingPriceAndDoesNotChangeValuesOnFailure() {
        DealItem item = new DealItem(deal, 1, offering(true, "10.00"), BigDecimal.ONE);

        assertThrows(IllegalArgumentException.class,
                () -> item.revise(new BigDecimal("2"), new BigDecimal("15.00"), " "));
        assertEquals(0, BigDecimal.ONE.compareTo(item.getQuantity()));
        assertEquals(0, new BigDecimal("10.00").compareTo(item.getAgreedPrice()));

        item.revise(new BigDecimal("2"), new BigDecimal("15.00"), "Согласовано с заказчиком");
        assertEquals(0, new BigDecimal("30.00").compareTo(item.getAmount()));
    }

    private ServiceOffering offering(boolean active, String price) {
        return ServiceOffering.builder()
                .name("Услуга")
                .basePrice(new BigDecimal(price))
                .active(active)
                .build();
    }
}
