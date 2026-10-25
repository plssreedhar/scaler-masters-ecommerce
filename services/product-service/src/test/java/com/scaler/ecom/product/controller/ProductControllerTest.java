package com.scaler.ecom.product.controller;

import com.scaler.ecom.product.config.SecurityConfig;
import com.scaler.ecom.product.dto.ProductRequest;
import com.scaler.ecom.product.dto.ProductResponse;
import com.scaler.ecom.product.exception.ProductNotFoundException;
import com.scaler.ecom.product.security.AuthenticatedUser;
import com.scaler.ecom.product.security.JwtVerifier;
import com.scaler.ecom.product.service.CategoryService;
import com.scaler.ecom.product.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ProductController.class, CategoryController.class})
@Import(SecurityConfig.class)
class ProductControllerTest {

    @Autowired MockMvc mvc;

    @MockitoBean ProductService productService;
    @MockitoBean CategoryService categoryService;
    @MockitoBean JwtVerifier jwtVerifier;

    private static final ProductResponse LAMP = new ProductResponse(7L, "SKU-7", "Lamp", "desc",
            new BigDecimal("999.00"), 5, true, null, 1L, "Electronics");

    private static final String VALID_BODY = """
            {"sku":"SKU-NEW","name":"Lamp","price":999.00,"stockQuantity":5,"categoryId":1}""";

    @BeforeEach
    void tokens() {
        when(jwtVerifier.verify(anyString())).thenReturn(Optional.empty());
        when(jwtVerifier.verify("admin")).thenReturn(Optional.of(new AuthenticatedUser(1L, "a@x.io", "ADMIN")));
        when(jwtVerifier.verify("customer")).thenReturn(Optional.of(new AuthenticatedUser(2L, "c@x.io", "CUSTOMER")));
    }

    @Test
    void productDetailIsPublic() throws Exception {
        when(productService.getById(7L)).thenReturn(LAMP);

        mvc.perform(get("/api/v1/products/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Lamp"))
                .andExpect(jsonPath("$.categoryName").value("Electronics"));
    }

    @Test
    void unknownProductReturns404() throws Exception {
        when(productService.getById(9L)).thenThrow(new ProductNotFoundException(9L));

        mvc.perform(get("/api/v1/products/9")).andExpect(status().isNotFound());
    }

    @Test
    void searchRoutesToSearchNotDetail() throws Exception {
        mvc.perform(get("/api/v1/products/search").param("q", "headphones")).andExpect(status().isOk());
        verify(productService).search("headphones", 0, 20);
    }

    @Test
    void batchAcceptsCommaSeparatedIds() throws Exception {
        when(productService.getByIds(List.of(1L, 2L))).thenReturn(List.of(LAMP));

        mvc.perform(get("/api/v1/products/batch").param("ids", "1,2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7));
    }

    @Test
    void createWithoutTokenIs401() throws Exception {
        mvc.perform(post("/api/v1/products").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createAsCustomerIs403() throws Exception {
        mvc.perform(post("/api/v1/products").header("Authorization", "Bearer customer")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void createAsAdminIs201() throws Exception {
        when(productService.create(any(ProductRequest.class))).thenReturn(LAMP);

        mvc.perform(post("/api/v1/products").header("Authorization", "Bearer admin")
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void createValidatesBody() throws Exception {
        mvc.perform(post("/api/v1/products").header("Authorization", "Bearer admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"bad sku!","name":"","price":-1,"stockQuantity":-5}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.sku").exists())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.price").exists())
                .andExpect(jsonPath("$.errors.stockQuantity").exists())
                .andExpect(jsonPath("$.errors.categoryId").exists());
    }

    @Test
    void deleteAsAdminIs204() throws Exception {
        mvc.perform(delete("/api/v1/products/7").header("Authorization", "Bearer admin"))
                .andExpect(status().isNoContent());
        verify(productService).delete(7L);
    }

    @Test
    void categoriesArePublicButCreateNeedsAdmin() throws Exception {
        mvc.perform(get("/api/v1/categories")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/categories").header("Authorization", "Bearer customer")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Toys"}"""))
                .andExpect(status().isForbidden());
    }
}
