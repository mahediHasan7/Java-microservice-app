package org.mahedi.order.controller;


import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mahedi.order.dto.*;
import org.mahedi.order.service.JwtClaimsService;
import org.mahedi.order.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * @WebMvcTest slice test for {@link OrderController}. It loads only the controller and its dependencies, not the full application context.
 */
@WebMvcTest(OrderController.class)
@AutoConfigureMockMvc(addFilters = false) // skip security filters; auth is not what this test is about
class OrderControllerTest {

    private static final UUID ORDER_ID = UUID.randomUUID();
    private static final UUID PRODUCT_ID = UUID.randomUUID();

    private static final OrderCreateDto VALID_ORDER_DTO = new OrderCreateDto(
            List.of(new OrderItemDto(PRODUCT_ID, 2)),
            new ShippingAddressDto("1 Main St", "Test City", "Some State", "Some Country", "12345")
    );

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @MockitoBean
    OrderService orderService;
    @MockitoBean
    JwtClaimsService jwtClaimsService;

    @Test
    void createOrder_validRequest_returns200() throws Exception {
        CustomerIdentity identity = new CustomerIdentity(1L, "user@test.com", "Test User");
        when(jwtClaimsService.extract(anyString())).thenReturn(identity);
        when(orderService.createOrder(any(OrderCreateDto.class), eq(identity)))
                .thenReturn(new OrderResponseDto());

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(VALID_ORDER_DTO)))
                .andExpect(status().isOk());

        verify(orderService).createOrder(any(OrderCreateDto.class), any(CustomerIdentity.class));
    }

    @Test
    void createOrder_serviceThrowsRuntimeException_returns400WithMessage() throws Exception {
        when(jwtClaimsService.extract(anyString()))
                .thenReturn(new CustomerIdentity(1L, "user@test.com", "Test User"));
        when(orderService.createOrder(any(OrderCreateDto.class), any(CustomerIdentity.class)))
                .thenThrow(new RuntimeException("Product: Keyboard has insufficient stock."));

        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(VALID_ORDER_DTO)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("insufficient stock")));
    }

    @Test
    void createOrder_invalidBody_returns400AndSkipsService() throws Exception {
        mockMvc.perform(post("/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer test-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(orderService);
    }

    @Test
    void getOrderById_existingOrder_returns200() throws Exception {
        when(orderService.getOrderById(ORDER_ID)).thenReturn(new OrderResponseDto());

        mockMvc.perform(get("/orders/{id}", ORDER_ID))
                .andExpect(status().isOk());
    }


    @Test
    void getOrderById_whenOrderDoesNotExits_thenReturn400() throws Exception {
        when(orderService.getOrderById(ORDER_ID)).thenThrow(new NoSuchElementException());

        mockMvc.perform(get("/orders/{id}", ORDER_ID))
                .andExpect(status().isBadRequest());
    }

}