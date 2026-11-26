package crm.server.deal;

import annotations.Endpoint;
import annotations.PathVariable;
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
import enums.RequestMethod;
import exceptions.RequestProcessException;
import jakarta.validation.Valid;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

import java.util.UUID;
import java.util.List;
import java.util.function.Supplier;

@TcpController
@RoutePrefix(pathPattern = "/deals")
public class DealController {
    private final DealService service;

    public DealController(DealService service) {
        this.service = service;
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/{id:_parse-UuidPathParam}")
    public DealView getDeal(@PathVariable("id") UUID id) {
        return execute(() -> service.getDeal(id));
    }

    @Endpoint(method = RequestMethod.GET, pathPattern = "/mine/active")
    public List<DealSummary> getMyActiveDeals() {
        return execute(service::getMyActiveDeals);
    }

    @Endpoint(method = RequestMethod.POST, pathPattern = "/{id:_parse-UuidPathParam}/items")
    public void addItem(@PathVariable("id") UUID id, @RequestBody @Valid AddDealItemRequest request) {
        execute(() -> { service.addItem(id, request.expectedVersion(), request.serviceId(), request.quantity()); return null; });
    }

    @Endpoint(method = RequestMethod.PATCH, pathPattern = "/{id:_parse-UuidPathParam}/items/{position:int}")
    public void reviseItem(@PathVariable("id") UUID id, @PathVariable("position") int position,
                           @RequestBody @Valid ReviseDealItemRequest request) {
        execute(() -> {
            service.reviseItem(id, request.expectedVersion(), position, request.quantity(),
                    request.agreedPrice(), request.priceChangeReason());
            return null;
        });
    }

    @Endpoint(method = RequestMethod.DELETE, pathPattern = "/{id:_parse-UuidPathParam}/items/{position:int}")
    public DealProposalTotal removeItem(@PathVariable("id") UUID id, @PathVariable("position") int position,
                                        @RequestBody @Valid RemoveDealItemRequest request) {
        return execute(() -> DealProposalTotal.builder()
                .amount(service.removeItem(id, request.expectedVersion(), position)).build());
    }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id:_parse-UuidPathParam}/owner")
    public void reassign(@PathVariable("id") UUID id, @RequestBody @Valid ReassignDealRequest request) {
        execute(() -> { service.reassign(id, request.expectedVersion(), request.ownerId()); return null; });
    }

    @Endpoint(method = RequestMethod.PUT, pathPattern = "/{id:_parse-UuidPathParam}")
    public void updateDetails(@PathVariable("id") UUID id, @RequestBody @Valid UpdateDealDetailsRequest request) {
        execute(() -> {
            service.updateDetails(id, request.expectedVersion(), request.title(), request.contactId(), request.plannedClose());
            return null;
        });
    }

    @Endpoint(method = RequestMethod.PATCH, pathPattern = "/{id:_parse-UuidPathParam}/stage")
    public void changeStage(@PathVariable("id") UUID id, @RequestBody @Valid ChangeDealStageRequest request) {
        execute(() -> { service.changeStage(id, request.expectedVersion(), DealStage.valueOf(request.stage()), request.reason()); return null; });
    }

    private <T> T execute(Supplier<T> command) {
        try {
            return command.get();
        } catch (AuthenticationCredentialsNotFoundException ex) {
            throw error(401, "Требуется вход в систему");
        } catch (AccessDeniedException ex) {
            throw error(403, ex.getMessage());
        } catch (OptimisticLockingFailureException ex) {
            throw error(409, "Данные были изменены другим сотрудником; обновите данные");
        } catch (IllegalStateException ex) {
            throw error(409, ex.getMessage());
        } catch (IllegalArgumentException | ConstraintViolationException ex) {
            throw error(400, ex.getMessage());
        }
    }

    private RequestProcessException error(int code, String description) {
        return new RequestProcessException("Ошибка обработки команды", null, code, description);
    }
}
