package org.mahedi.product.service;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mahedi.product.config.RabbitMQConfig;
import org.mahedi.product.dto.ProductCreateDto;
import org.mahedi.product.dto.ProductResponseDto;
import org.mahedi.product.entity.Product;
import org.mahedi.product.event.ProductEvents.OrderItemEvent;
import org.mahedi.product.event.ProductEvents.StockResultEvent;
import org.mahedi.product.mapper.ProductMapper;
import org.mahedi.product.messaging.publisher.ProductEventPublisher;
import org.mahedi.product.repository.ProductRepository;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private ProductMapper productMapper;
    @Mock
    private ProductEventPublisher eventPublisher;

    @InjectMocks
    private ProductServiceImpl productService;


    @Test
    void findAllProducts_whenProductsExists_thenReturnMappedDtos() {

        List<Product> products = productList();

        List<ProductResponseDto> dtos = List.of(
                new ProductResponseDto(),
                new ProductResponseDto(),
                new ProductResponseDto()
        );
        when(productRepository.findAll()).thenReturn(products);
        when(productMapper.toProductResponseDtoList(products)).thenReturn(dtos);

        List<ProductResponseDto> result = productService.findAllProducts();

        assertThat(result).hasSize(3);
        verify(productRepository).findAll();
        verify(productMapper).toProductResponseDtoList(products);
    }

    @Test
    void findProductById_whenProductExists_thenReturnMappedDto() {
        Product product = productList().getFirst();
        ProductResponseDto dto = new ProductResponseDto();
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));
        when(productMapper.toProductResponseDto(product)).thenReturn(dto);

        ProductResponseDto result = productService.findProductById(product.getId());

        assertThat(result).isSameAs(dto); // assert that the returned dto is the same as the mocked dto
        verify(productRepository).findById(product.getId()); // verify that same product id is used as given in service call
        verify(productMapper).toProductResponseDto(product); // verify that same product is used that returned from repository
    }


    @Test
    void findProductById_whenProductDoesNotExist_thenThrowException() {
        Product product = productList().getFirst();
        when(productRepository.findById(product.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findProductById(product.getId()))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Product with ID " + product.getId() + " not found.");

        verifyNoInteractions(productMapper); // verify that mapper is not called when product is not found
    }

    @Test
    void createProduct_whenSkuDoesNotExist_thenReturnCreatedProduct() {
        ProductCreateDto createDto = productCreateDto("SKU004");
        Product product = new Product();
        ProductResponseDto responseDto = new ProductResponseDto();


        when(productRepository.existsBySku(createDto.getSku())).thenReturn(false);
        when(productMapper.toProductEntity(createDto)).thenReturn(product);
        when(productRepository.save(product)).thenReturn(product);
        when(productMapper.toProductResponseDto(product)).thenReturn(responseDto);

        ProductResponseDto result = productService.createProduct(createDto);

        assertThat(result).isSameAs(responseDto);
        verify(productRepository).save(product);
    }

    @Test
    void createProduct_whenSkuExists_thenThrowException() {
        ProductCreateDto createDto = productCreateDto("SKU004");
        when(productRepository.existsBySku(createDto.getSku())).thenReturn(true);

        assertThatThrownBy(() -> productService.createProduct(createDto))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Product with SKU " + createDto.getSku() + " already exists.");

        verifyNoInteractions(productMapper); // verify that mapper is not called when sku already exists
        verify(productRepository, never()).save(any()); // verify that save is not called when sku already exists
    }


    @Test
    void updateProduct_whenProductExistsAndSkuIsUnique_thenReturnUpdatedProduct() {
        // The mapper is mocked, so building an "updatedProduct" and a response
        // from updateDto and then asserting they match only proved the mock returns what we told it to.
        Product existing = product("SKU001", 100);
        ProductCreateDto updateDto = productCreateDto("SKU_UPDATED");
        ProductResponseDto responseDto = new ProductResponseDto();

        when(productRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(productRepository.existsBySku("SKU_UPDATED")).thenReturn(false);
        // returned same product, because the mapper is mocked, so we don't care about the actual updated product
        when(productRepository.save(existing)).thenReturn(existing);
        when(productMapper.toProductResponseDto(existing)).thenReturn(responseDto);

        ProductResponseDto result = productService.updateProduct(existing.getId(), updateDto);

        // the result should be same as the mocked responseDto, because the mapper is mocked to return it
        assertThat(result).isSameAs(responseDto);
        // updateProductEntity returns void, so a stub cannot prove it was called.
        verify(productMapper).updateProductEntity(existing, updateDto);
    }

    @Test
    void reserveStock_whenStockIsSufficient_thenReduceStockAndPublishEvent() {
        Product product = productList().getFirst();
        UUID orderId = UUID.randomUUID();
        OrderItemEvent itemEvent = new OrderItemEvent(product.getId(), 1);
        List<OrderItemEvent> items = List.of(itemEvent);
        ArgumentCaptor<StockResultEvent> captor = ArgumentCaptor.forClass(StockResultEvent.class);

        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));

        productService.reserveStock(orderId, items);

        assertThat(product.getStock()).isEqualTo(99); // stock should be reduced by 1
        verify(productRepository).save(product);
        // verify that the event published with the correct orderId and success=true
        verify(eventPublisher).publish(eq(RabbitMQConfig.STOCK_RESULT_ROUTING_KEY), captor.capture());
        assertThat(captor.getValue().orderId()).isEqualTo(orderId);
        assertThat(captor.getValue().success()).isTrue();
    }

    @Test
    void reserveStock_whenStockIsInsufficient_thenThrowExceptionAndPublishEvent() {
        Product product = productList().getFirst();
        Integer originalStock = product.getStock();
        UUID orderId = UUID.randomUUID();
        OrderItemEvent itemEvent = new OrderItemEvent(product.getId(), 200); // request more than available stock
        List<OrderItemEvent> items = List.of(itemEvent);
        ArgumentCaptor<StockResultEvent> captor = ArgumentCaptor.forClass(StockResultEvent.class);

        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> productService.reserveStock(orderId, items))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("insufficient stock");

        assertThat(product.getStock()).isEqualTo(originalStock); // stock should not be reduced
        verify(productRepository, never()).save(any()); // verify that save is not called when stock is insufficient
        // verify that event is published with correct orderId and success = false
        verify(eventPublisher).publish(eq(RabbitMQConfig.STOCK_RESULT_ROUTING_KEY), captor.capture());
        assertThat(captor.getValue().orderId()).isEqualTo(orderId);
        assertThat(captor.getValue().success()).isFalse();
    }

    @Test
    void adjustStock_whenStockIsSufficient_thenReduceStock() {
        Product product = productList().getFirst();
        Integer originalStock = product.getStock();
        OrderItemEvent itemEvent = new OrderItemEvent(product.getId(), 1); // request 1
        List<OrderItemEvent> items = List.of(itemEvent);

        // returning the same java object reference for product when findById is called, so that we can verify the stock change on the same object
        when(productRepository.findById(product.getId())).thenReturn(Optional.of(product));

        productService.adjustStock(items); // items has same object reference as product, so stock will be adjusted by increasing

        assertThat(product.getStock()).isEqualTo(originalStock + 1); // stock should be reduced by 1
        verify(productRepository).save(product);
    }

    @Test
    void adjustStock_whenProductIsNotFound_thenThrowException() {
        Product product = productList().getFirst();
        Integer originalStock = product.getStock();
        OrderItemEvent itemEvent = new OrderItemEvent(product.getId(), 1); // request 1
        List<OrderItemEvent> items = List.of(itemEvent);

        when(productRepository.findById(product.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.adjustStock(items))
                .isInstanceOf(NoSuchElementException.class);

        // lookup should be attempted for the product id, and stock should not be changed
        verify(productRepository).findById(product.getId());
        assertThat(product.getStock()).isEqualTo(originalStock);

        verify(productRepository, never()).save(any()); // verify that save is not called when product is not found
    }

    private @NonNull List<Product> productList() {
        Product product1 = new Product();
        product1.setId(java.util.UUID.randomUUID());
        product1.setName("Product 1");
        product1.setSku("SKU001");
        product1.setPrice(1000L);
        product1.setStock(100);

        Product product2 = new Product();
        product2.setId(java.util.UUID.randomUUID());
        product2.setName("Product 2");
        product2.setSku("SKU002");
        product2.setPrice(2000L);
        product2.setStock(200);

        Product product3 = new Product();
        product3.setId(java.util.UUID.randomUUID());
        product3.setName("Product 3");
        product3.setSku("SKU003");
        product3.setPrice(3000L);
        product3.setStock(300);

        return List.of(product1, product2, product3);
    }

    private Product product(String sku, int stock) {
        return Product.builder()
                .id(UUID.randomUUID())
                .name("Product " + sku)
                .sku(sku)
                .price(1000L)
                .stock(stock)
                .build();
    }

    // CHANGED: takes the sku as a parameter so each test states the SKU it cares about.
    private ProductCreateDto productCreateDto(String sku) {
        ProductCreateDto createDto = new ProductCreateDto();
        createDto.setName("New Product");
        createDto.setSku(sku);
        createDto.setPrice(4000L);
        createDto.setStock(400);
        return createDto;
    }
}
