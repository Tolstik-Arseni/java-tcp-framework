package crm.client.model;

import crm.common.dto.auth.CurrentUserView;

public final class Session {
    private final javafx.beans.property.BooleanProperty busy =
        new javafx.beans.property.SimpleBooleanProperty();
    public javafx.beans.property.BooleanProperty busyProperty() {
        return busy;
    }
    private String token;
    private CurrentUserView user;
    public String token() {
        return token;
    }
    public CurrentUserView user() {
        return user;
    }
    public void set(String token, CurrentUserView user) {
        this.token = token;
        this.user = user;
    }
    public void clear() {
        token = null;
        user = null;
    }
}
