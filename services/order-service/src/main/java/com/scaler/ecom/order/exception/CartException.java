package com.scaler.ecom.order.exception;

/** Invalid cart operation or cart content (empty cart, limits exceeded, unknown product). → 400 */
public class CartException extends RuntimeException {
    public CartException(String message) {
        super(message);
    }
}
