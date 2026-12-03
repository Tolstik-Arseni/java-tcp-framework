package integration.validation;

import config.FrameworkBuilder;
import core.interfaces.FrameworkPlugin;
import jakarta.validation.Validator;

import java.util.Objects;

public class JakartaValidationPlugin implements FrameworkPlugin {
    private final Validator validator;

    public JakartaValidationPlugin(Validator validator) {
        this.validator = Objects.requireNonNull(validator);
    }

    @Override
    public void configure(FrameworkBuilder builder) {
        builder.argumentValidator(new JakartaArgumentValidator(validator));
    }
}
