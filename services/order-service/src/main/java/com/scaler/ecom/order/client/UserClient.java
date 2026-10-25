package com.scaler.ecom.order.client;

import com.scaler.ecom.order.config.ServicesProperties;
import com.scaler.ecom.order.exception.AddressNotFoundException;
import com.scaler.ecom.order.exception.DownstreamServiceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Reads the caller's own address from user-service, forwarding the caller's JWT.
 * user-service enforces ownership (another user's address id → 404), so order-service never trusts a raw address id.
 */
@Component
public class UserClient {

    private final RestClient restClient;

    public UserClient(RestClient.Builder builder, ServicesProperties props) {
        this.restClient = builder.clone().baseUrl(props.userBaseUrl()).build();
    }

    public AddressSnapshot getMyAddress(Long addressId, String authorizationHeader) {
        try {
            return restClient.get()
                    .uri("/api/v1/users/me/addresses/{id}", addressId)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .body(AddressSnapshot.class);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                throw new AddressNotFoundException(addressId);
            }
            throw new DownstreamServiceException("user-service", e);
        } catch (RestClientException e) {
            throw new DownstreamServiceException("user-service", e);
        }
    }
}
