package crm.client.network;

public class ServerException extends Exception {
    private final int status;
    public ServerException(int status, String message) {
        super(message);
        this.status = status;
    }
    public int status() {
        return status;
    }
}
