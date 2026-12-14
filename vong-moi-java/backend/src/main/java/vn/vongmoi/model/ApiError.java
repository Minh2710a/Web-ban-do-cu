package vn.vongmoi.model;

/** An expected application failure, translated to JSON by the controller. */
public final class ApiError extends RuntimeException {
    public final int status;

    private ApiError(int status, String message) {
        super(message);
        this.status = status;
    }

    public static ApiError error(int status, String message) {
        return new ApiError(status, message);
    }
}
