package crm.server.network;

import core.interfaces.ExceptionMapper;
import crm.common.protocol.Response;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

@Component
public class BusinessExceptionMapper implements ExceptionMapper {
    @Override
    public boolean supports(Throwable exception) {
        return exception instanceof OptimisticLockingFailureException || exception instanceof DataIntegrityViolationException
                || exception instanceof IllegalStateException
                || exception instanceof IllegalArgumentException || exception instanceof ConstraintViolationException;
    }

    @Override
    public Response map(Throwable exception) {
        if (exception instanceof OptimisticLockingFailureException)
            return new Response(409, "Ошибка обработки команды", "Данные были изменены другим сотрудником; обновите данные");
        if (exception instanceof DataIntegrityViolationException)
            return new Response(409, "Ошибка обработки команды", "Нарушено ограничение целостности данных");

        int status = exception instanceof IllegalStateException ? 409 : 400;
        return new Response(status, "Ошибка обработки команды", exception.getMessage());
    }
}
