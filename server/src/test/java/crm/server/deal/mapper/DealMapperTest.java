package crm.server.deal.mapper;

import com.fasterxml.jackson.databind.ObjectMapper;
import crm.server.customer.Customer;
import crm.server.deal.Deal;
import crm.server.deal.DealItem;
import crm.server.deal.DealItemId;
import crm.server.deal.DealStage;
import crm.server.deal.ServiceOffering;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DealMapperTest {
    private static AnnotationConfigApplicationContext context;
    private static DealMapper mapper;

    @BeforeAll
    static void setUp() {
        context = new AnnotationConfigApplicationContext(DealMapperImpl.class);
        mapper = context.getBean(DealMapper.class);
    }

    @AfterAll
    static void close() {
        context.close();
    }

    @Test
    void mapsNestedIdsStageAndCollections() {
        UUID customerId = UUID.randomUUID();
        Deal deal = mock(Deal.class);
        Customer customer = mock(Customer.class);
        when(customer.getId()).thenReturn(customerId);
        when(deal.getCustomer()).thenReturn(customer);
        when(deal.getStage()).thenReturn(DealStage.DISCOVERY);
        when(deal.getTitle()).thenReturn("Разработка");

        var result = mapper.toSummaries(List.of(deal));

        assertEquals(1, result.size());
        assertEquals(customerId, result.getFirst().customerId());
        assertEquals("DISCOVERY", result.getFirst().stage());
        assertEquals("Разработка", result.getFirst().title());
        assertNull(mapper.toSummary(null));
        assertNull(mapper.toSummaries(null));

        when(deal.getCustomer()).thenReturn(null);
        assertNull(mapper.toSummary(deal).customerId());
    }

    @Test
    void mapsItemAndPreservesJsonShape() throws Exception {
        UUID serviceId = UUID.randomUUID();
        DealItem item = mock(DealItem.class);
        ServiceOffering service = mock(ServiceOffering.class);
        when(service.getId()).thenReturn(serviceId);
        when(service.getName()).thenReturn("Услуга");
        when(item.getId()).thenReturn(new DealItemId(UUID.randomUUID(), 3));
        when(item.getService()).thenReturn(service);
        when(item.getQuantity()).thenReturn(new BigDecimal("2.50"));
        when(item.getAgreedPrice()).thenReturn(new BigDecimal("19.95"));

        var result = mapper.toItemView(item, new BigDecimal("49.87"));

        assertEquals(3, result.positionNo());
        assertEquals(serviceId, result.serviceId());
        assertEquals("Услуга", result.serviceName());
        assertEquals(new BigDecimal("49.87"), result.amount());
        var mapperForJson = new ObjectMapper();
        assertEquals(result, mapperForJson.readValue(mapperForJson.writeValueAsBytes(result), result.getClass()));
        assertNull(mapper.toItemView(null, null));

        when(item.getService()).thenReturn(null);
        assertNull(mapper.toItemView(item, BigDecimal.ZERO).serviceId());
    }
}
