package crm.server.lead;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestBody;
import annotations.RequestParam;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.lead.ConvertLeadRequest;
import crm.common.dto.lead.ConvertLeadResult;
import crm.common.dto.lead.CustomerMatchView;
import crm.common.dto.lead.CreateLeadRequest;
import crm.common.dto.lead.LeadMatchesView;
import crm.common.dto.lead.LeadView;
import crm.common.dto.lead.AssignLeadRequest;
import crm.common.dto.lead.ChangeLeadStatusRequest;
import crm.common.dto.lead.RecordLeadContactRequest;
import crm.common.dto.interaction.InteractionView;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@TcpController
@Component
@RoutePrefix(pathPattern = "/leads")
@PreAuthorize("isAuthenticated()")
public class LeadController {
    private final LeadService service;

    public LeadController(LeadService service) {
        this.service = service;
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/matches")
    public LeadMatchesView registrationMatches(@RequestParam(name = "organizationName") String organizationName,
                                                @RequestParam(name = "contactName") String contactName,
                                                @RequestParam(name = "phone", required = false) String phone,
                                                @RequestParam(name = "email", required = false) String email,
                                                @RequestParam(name = "source") String source,
                                                @RequestParam(name = "need") String need) {
        return service.findRegistrationMatches(new CreateLeadRequest(organizationName, contactName, phone, email, source, need, false));
    }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/")
    public LeadView create(@RequestBody @Valid CreateLeadRequest request) { return service.create(request); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/mine")
    public List<LeadView> mine() { return service.listMine(); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/all")
    public List<LeadView> all() { return service.listAll(); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}")
    public LeadView get(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) { return service.get(id); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/unassigned")
    public List<LeadView> unassigned() { return service.listUnassigned(); }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id}/owner")
    public void assign(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                       @RequestBody @Valid AssignLeadRequest request) {
        service.assign(id, request.expectedVersion(), request.managerId(), request.reason());
    }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/contacts")
    public void contact(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                        @RequestBody @Valid RecordLeadContactRequest request) { service.recordContact(id, request); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}/interactions")
    public List<InteractionView> history(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) {
        return service.history(id);
    }

    @Endpoint(method = RequestMethod.PATCH, pathPattern = "/{id}/status")
    public void status(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                       @RequestBody @Valid ChangeLeadStatusRequest request) {
        service.changeStatus(id, request.expectedVersion(), request.status(), request.reason(),
                request.needConfirmed(), request.interestConfirmed());
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}/conversion-candidates")
    public List<CustomerMatchView> findCandidates(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) {
        return service.findConversionCandidates(id);
    }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/convert")
    public ConvertLeadResult convert(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id,
                                     @RequestBody @Valid ConvertLeadRequest request) {
        return service.convert(id, request);
    }
}
