package vn.vongmoi.model;

/** Request identity passed to services without depending on the HTTP server. */
public final class RequestContext {
    public final String clientIp;
    public final String sessionToken;
    // null leaves the cookie unchanged; an empty token clears it on logout.
    public String responseSessionToken;

    public RequestContext(String clientIp, String sessionToken) {
        this.clientIp = clientIp;
        this.sessionToken = sessionToken;
    }
}
