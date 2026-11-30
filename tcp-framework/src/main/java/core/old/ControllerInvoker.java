package core.old;

import annotations.ErrorSource;
import exceptions.RequestProcessException;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class ControllerInvoker {
    public Object invoke(HandlerMethod handler, Object[] args) {
        Method method = handler.method();
        Object controller = handler.controller();

        ErrorSource errorSource = method.getAnnotation(ErrorSource.class);

        String source = errorSource != null
                ? errorSource.value()
                : method.getDeclaringClass().getSimpleName() + "." + method.getName();

        try {
            return method.invoke(controller, args);
        } catch (InvocationTargetException e) {
            Throwable real = e.getTargetException();

            if (real instanceof RequestProcessException RequestProcessException) {
                RequestProcessException.addSource(source);
                throw RequestProcessException;
            }

            throw new RequestProcessException(
                    "Internal server error",
                    e,
                    500,
                    "Ошибка в " + source + ": " + real.getMessage()
            );
        } catch (Exception e) {
            throw new RequestProcessException(
                    "Internal server error",
                    e,
                    500,
                    "Ошибка в " + source + ": " + e.getMessage()
            );
        }
    }
}
