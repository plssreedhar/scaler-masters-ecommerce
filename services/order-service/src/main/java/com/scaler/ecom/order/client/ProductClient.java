package com.scaler.ecom.order.client;

import com.scaler.ecom.order.config.ServicesProperties;
import com.scaler.ecom.order.exception.DownstreamServiceException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Synchronous call to product-service's batch endpoint: one HTTP call per cart/checkout, not one per item. */
@Component
public class ProductClient {

    private final RestClient restClient;

    public ProductClient(RestClient.Builder builder, ServicesProperties props) {
        this.restClient = builder.clone().baseUrl(props.productBaseUrl()).build();
    }

    /** @return active products by id; ids that are unknown/inactive are absent from the map. */
    public Map<Long, ProductSnapshot> getProducts(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        try {
            List<ProductSnapshot> products = restClient.get()
                    .uri(uri -> uri.path("/api/v1/products/batch").queryParam("ids", ids.toArray()).build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<ProductSnapshot>>() { });
            return products == null ? Map.of()
                    : products.stream().collect(Collectors.toMap(ProductSnapshot::id, Function.identity()));
        } catch (RestClientException e) {
            throw new DownstreamServiceException("product-service", e);
        }
    }
}
