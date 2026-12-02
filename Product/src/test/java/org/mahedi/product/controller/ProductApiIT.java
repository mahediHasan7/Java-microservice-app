package org.mahedi.product.controller;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mahedi.product.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


/**
 * Whole stack, nothing mocked: HTTP -> controller -> validation -> mapper -> service -> PostgreSQL.
 * This is the only test that runs the real MapStruct mapper, because the unit tests mock it.
 * RabbitMQ is only here so the app's listeners have a broker to connect to; these tests send no events.
 */
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        // keep the app standalone: no Eureka / Config Server needed in tests
        "eureka.client.enabled=false",
        "spring.cloud.discovery.enabled=false",
        "spring.cloud.config.enabled=false"
})
@AutoConfigureMockMvc(addFilters = false)
@Testcontainers
class ProductApiIT {

    private static final String CREATE_BODY = """
            {
              "name": "Keyboard",
              "sku": "KB-001",
              "price": 1000,
              "stock": 10,
              "description": "Mechanical keyboard",
              "imageUrl": "https://example.com/kb.jpg"
            }
            """;

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ProductRepository productRepository;

    @BeforeEach
    void cleanDatabase() {
        // SKU is unique, so we need to clean up between tests, otherwise the second test will fail with a duplicate SKU error
        productRepository.deleteAll();
    }

    @Test
    void createProduct_thenGetById_returnsAllFieldsMappedCorrectly() throws Exception {
        String id = createProduct(CREATE_BODY);

        mockMvc.perform(get("/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Keyboard"))
                .andExpect(jsonPath("$.sku").value("KB-001"))
                .andExpect(jsonPath("$.price").value(1000))
                .andExpect(jsonPath("$.stock").value(10))
                .andExpect(jsonPath("$.description").value("Mechanical keyboard"))
                .andExpect(jsonPath("$.imageUrl").value("https://example.com/kb.jpg"));
    }

    @Test
    void updateProduct_thenGetById_returnsUpdatedFieldsAndSameId() throws Exception {
        String id = createProduct(CREATE_BODY);
        // updated all the fields including sku
        String update = """
                {
                  "name": "Keyboard Pro",
                  "sku": "UPDATED-0011",
                  "price": 1500,
                  "stock": 8,
                  "description": "Updated description",
                  "imageUrl": "https://example.com/kb-pro.jpg"
                }
                """;

        mockMvc.perform(put("/products/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isOk());

        // verify that the updated product is returned with the updated fields and the same id
        mockMvc.perform(get("/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Keyboard Pro"))
                .andExpect(jsonPath("$.sku").value("UPDATED-0011"))
                .andExpect(jsonPath("$.price").value(1500))
                .andExpect(jsonPath("$.stock").value(8))
                .andExpect(jsonPath("$.description").value("Updated description"))
                .andExpect(jsonPath("$.imageUrl").value("https://example.com/kb-pro.jpg"));
    }

    @Test
    void createProduct_duplicateSku_returns400() throws Exception {
        // Create the product and then try to create it again with the same SKU, which should fail
        createProduct(CREATE_BODY);

        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CREATE_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("already exists")));
    }


    /**
     * POSTs a product, asserts 200, and returns the generated id.
     */
    private String createProduct(String body) throws Exception {
        String response = mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }
}