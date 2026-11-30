package core.interfaces;

import crm.common.protocol.Response;

public interface ExceptionMapper {
    boolean supports(Throwable exception);
    Response map(Throwable exception);
}
