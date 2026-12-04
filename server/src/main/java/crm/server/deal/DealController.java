package crm.server.deal;

import annotations.Endpoint;
import annotations.PathVariable;
import annotations.ProcessedBy;
import annotations.RequestBody;
import annotations.RoutePrefix;
import annotations.TcpController;
import crm.common.dto.deal.AddDealItemRequest;
import crm.common.dto.deal.ChangeDealStageRequest;
import crm.common.dto.deal.DealSummary;
import crm.common.dto.deal.DealView;
import crm.common.dto.deal.DealProposalTotal;
import crm.common.dto.deal.RemoveDealItemRequest;
import crm.common.dto.deal.ReassignDealRequest;
import crm.common.dto.deal.UpdateDealDetailsRequest;
import crm.common.dto.deal.ReviseDealItemRequest;
import crm.server.network.processor.UuidPathParam;
import enums.RequestMethod;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.List;

@TcpController
@Component
@RoutePrefix(pathPattern = "/deals")
@PreAuthorize("isAuthenticated()")
public class DealController {
    private final DealService service;

    public DealController(DealService service) {
        this.service = service;
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id}")
    public DealView getDeal(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id) {
        return service.getDeal(id);
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/mine/active")
    public List<DealSummary> getMyActiveDeals() {
        return service.getMyActiveDeals();
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/mine")
    public List<DealSummary> getMyDeals() { return service.getMyDeals(); }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/all")
    public List<DealSummary> getDepartmentDeals() { return service.getDepartmentDeals(); }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id}/items")
    public void addItem(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id, @RequestBody @Valid AddDealItemRequest request) {
        service.addItem(id, request.expectedVersion(), request.serviceId(), request.quantity(), request.proposalChangeReason());
    }

    @Endpoint(method = RequestMethod.PATCH, pathPattern = "/{id}/items/{position}")
    public void reviseItem(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id, @PathVariable("position") int position,
                           @RequestBody @Valid ReviseDealItemRequest request) {
        service.reviseItem(id, request.expectedVersion(), position, request.quantity(),
                request.agreedPrice(), request.priceChangeReason(), request.proposalChangeReason(), request.serviceId());
    }

    @Endpoint(method = RequestMethod.DELETE, pathPattern = "/{id}/items/{position}")
    public DealProposalTotal removeItem(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id, @PathVariable("position") int position,
                                        @RequestBody @Valid RemoveDealItemRequest request) {
        return DealProposalTotal.builder()
                .amount(service.removeItem(id, request.expectedVersion(), position, request.proposalChangeReason())).build();
    }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id}/owner")
    public void reassign(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id, @RequestBody @Valid ReassignDealRequest request) {
        service.reassign(id, request.expectedVersion(), request.ownerId());
    }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id}")
    public void updateDetails(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id, @RequestBody @Valid UpdateDealDetailsRequest request) {
        service.updateDetails(id, request.expectedVersion(), request.title(), request.contactId(), request.plannedClose());
    }

    @Endpoint(method = RequestMethod.PATCH, pathPattern = "/{id}/stage")
    public void changeStage(@PathVariable("id") @ProcessedBy(UuidPathParam.class) UUID id, @RequestBody @Valid ChangeDealStageRequest request) {
        service.changeStage(id, request.expectedVersion(), request.expectedProposalRevision(), DealStage.valueOf(request.stage()), request.reason());
    }

}
