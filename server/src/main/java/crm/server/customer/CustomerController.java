package crm.server.customer;

import annotations.*;
import crm.common.dto.customer.ChangeCustomerArchiveRequest;
import crm.common.dto.customer.CustomerView;
import crm.common.dto.customer.ContactRequest;
import crm.common.dto.customer.ContactView;
import crm.common.dto.customer.UpdateCustomerRequest;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@TcpController
@Component
@RoutePrefix(pathPattern = "/customers")
@PreAuthorize("isAuthenticated()")
public class CustomerController {
    private final CustomerService service;

    public CustomerController(CustomerService service) { this.service = service; }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}")
    public CustomerView get(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) { return service.get(id); }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id}")
    public void update(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                       @RequestBody @Valid UpdateCustomerRequest request) { service.update(id, request); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}/contacts")
    public List<ContactView> contacts(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) { return service.contacts(id); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/contacts")
    public ContactView createContact(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                                     @RequestBody @Valid ContactRequest request) { return service.createContact(id, request); }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id}/contacts/{contactId}")
    public void updateContact(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                              @PathVariable("contactId") @ProcessedBy(UuidPathParam.class) UUID contactId,
                              @RequestBody @Valid ContactRequest request) { service.updateContact(id, contactId, request); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/active")
    public List<CustomerView> active() { return service.list(false); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/archived")
    public List<CustomerView> archived() { return service.list(true); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/archive")
    public void archive(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                        @RequestBody @Valid ChangeCustomerArchiveRequest request) {
        service.changeArchiveState(id, request.expectedVersion(), true);
    }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/restore")
    public void restore(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                        @RequestBody @Valid ChangeCustomerArchiveRequest request) {
        service.changeArchiveState(id, request.expectedVersion(), false);
    }
}
