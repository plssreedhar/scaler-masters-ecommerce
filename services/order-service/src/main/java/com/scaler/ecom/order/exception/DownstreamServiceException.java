package com.scaler.ecom.order.exception;

/** A dependency (product-service / user-service) is unreachable or failed. → 503 */
public class DownstreamServiceException extends RuntimeException {
    public DownstreamServiceException(String service, Throwable cause) {
        super(service + " is unavailable, please retry", cause);
    }
}
