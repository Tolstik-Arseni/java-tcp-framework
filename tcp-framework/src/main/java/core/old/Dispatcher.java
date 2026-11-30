package core.old;

import network.RequestContext;

public class Dispatcher {
    private final Router router;

    public Dispatcher() {
        this(new Router());
    }

    public Dispatcher(Router router) {
        this.router = router;
    }

    public Dispatcher registerController(Object controller) {
        router.registerController(controller);
        return this;
    }

    public String service(RequestContext req) {
        return router.handle(req);
    }
}
