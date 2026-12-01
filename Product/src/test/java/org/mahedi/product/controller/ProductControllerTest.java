package org.mahedi.product.controller;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.mahedi.product.dto.ProductCreateDto;
import org.mahedi.product.dto.ProductResponseDto;
import org.mahedi.product.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
public class ProductControllerTest {

    private static final UUID PRODUCT_ID = UUID.randomUUID();

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ProductService productService;


    @Test
    void getAllProducts_whenProductsExist_thenReturn200AndProductList() throws Exception {
        List<ProductResponseDto> products = getProducts();
        when(productService.findAllProducts()).thenReturn(products);

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(products.size())));
    }

    @Test
    void getAllProducts_whenNoProductsExist_thenReturn200AndEmptyList() throws Exception {
        when(productService.findAllProducts()).thenReturn(List.of());

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void getProductById_whenProductExists_thenReturn200AndProduct() throws Exception {
        UUID productId = UUID.randomUUID();
        ProductResponseDto dto = getProductResponseDto(productId);
        when(productService.findProductById(productId)).thenReturn(dto);

        mockMvc.perform(get("/products/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(productId.toString()))
                .andExpect(jsonPath("$.name").value("Wireless Headphones"));
    }

    @Test
    void createProduct_whenValidRequest_thenReturn200AndCreatedProduct() throws Exception {

        ProductResponseDto createdProduct = getProductResponseDto(PRODUCT_ID);
        when(productService.createProduct(any())).thenReturn(createdProduct);

        String requestBody = getRequestBody();

        mockMvc.perform(post("/products")
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(PRODUCT_ID.toString()))
                .andExpect(jsonPath("$.name").value("Wireless Headphones"));
    }


    @Test
    void createProduct_whenInvalidRequest_thenReturn400() throws Exception {
        String invalidRequestBody = """
                {
                    "name": "",
                    "sku": "",
                    "price": -10,
                    "stock": -5
                }
                """;

        mockMvc.perform(post("/products")
                        .contentType("application/json")
                        .content(invalidRequestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateProduct_whenValidRequest_thenReturn200AndUpdatedProduct() throws Exception {
        ProductResponseDto updatedProduct = getProductResponseDto(PRODUCT_ID);
        when(productService.updateProduct(any(), any())).thenReturn(updatedProduct);

        String requestBody = getRequestBody();

        mockMvc.perform(put("/products/{id}", PRODUCT_ID)
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(PRODUCT_ID.toString()))
                .andExpect(jsonPath("$.name").value("Wireless Headphones"));
    }


    private List<ProductResponseDto> getProducts() {
        return List.of(
                new ProductResponseDto(
                        UUID.randomUUID(),
                        "Wireless Headphones",
                        "WH-12345",
                        500,
                        9999L,
                        "https://example.com/images/wireless-headphones.jpg",
                        "High-quality wireless headphones with noise cancellation."
                ),
                new ProductResponseDto(
                        UUID.randomUUID(),
                        "Smartphone",
                        "SP-67890",
                        300,
                        49999L,
                        "https://example.com/images/smartphone.jpg",
                        "Latest model smartphone with advanced features."
                )
        );
    }


    private ProductCreateDto getProductCreateDto() {
        return new ProductCreateDto(
                "Wireless Headphones",
                "WH-12345",
                9999L,
                500,
                "https://example.com/images/wireless-headphones.jpg",
                "High-quality wireless headphones with noise cancellation."
        );
    }

    private ProductResponseDto getProductResponseDto(UUID productId) {
        ProductCreateDto productCreateDto = getProductCreateDto();
        return new ProductResponseDto(
                productId,
                productCreateDto.getName(),
                productCreateDto.getSku(),
                productCreateDto.getStock(),
                productCreateDto.getPrice(),
                productCreateDto.getImageUrl(),
                productCreateDto.getDescription()
        );
    }

    private @NonNull String getRequestBody() {
        ProductCreateDto productCreateDto = getProductCreateDto();
        return String.format("""
                {
                    "name": "%s",
                    "sku": "%s",
                    "price": %d,
                    "stock": %d,
                    "imageUrl": "%s",
                    "description": "%s"
                }
                """, productCreateDto.getName(), productCreateDto.getSku(), productCreateDto.getPrice(), productCreateDto.getStock(), productCreateDto.getImageUrl(), productCreateDto.getDescription());
    }

}
