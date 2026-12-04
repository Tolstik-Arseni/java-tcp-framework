package crm.server.network.processor;

import core.processors.PathVariableProcessor;

import java.util.UUID;

public class UuidPathParam implements PathVariableProcessor<UUID> {
    @Override
    public UUID parse(String value) {
        UUID id = UUID.fromString(value);
        if (!id.toString().equalsIgnoreCase(value))
            throw new IllegalArgumentException("Некорректный UUID");
        return id;
    }

    @Override
    public boolean matches(String value) {
        try {
            parse(value);
            return true;
        } catch (IllegalArgumentException | NullPointerException ex) {
            return false;
        }
    }
}
