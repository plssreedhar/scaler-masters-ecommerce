package com.scaler.ecom.order.exception;

import java.util.List;

/** Cart items that can't be fulfilled right now (out of stock / removed from catalog). → 409 */
public class CheckoutConflictException extends RuntimeException {

    private final List<String> problems;

    public CheckoutConflictException(List<String> problems) {
        super("Some cart items cannot be ordered");
        this.problems = List.copyOf(problems);
    }

    public List<String> getProblems() {
        return problems;
    }
}
