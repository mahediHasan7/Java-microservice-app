package org.mahedi.product.service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.mahedi.product.config.RabbitMQConfig;
import org.mahedi.product.dto.ProductCreateDto;
import org.mahedi.product.dto.ProductResponseDto;
import org.mahedi.product.entity.Product;
import org.mahedi.product.event.ProductEvents.OrderItemEvent;
import org.mahedi.product.event.ProductEvents.StockResultEvent;
import org.mahedi.product.mapper.ProductMapper;
import org.mahedi.product.messaging.publisher.ProductEventPublisher;
import org.mahedi.product.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final ProductEventPublisher eventPublisher;

    @Override
    public List<ProductResponseDto> findAllProducts() {
        List<Product> products = productRepository.findAll();
        return productMapper.toProductResponseDtoList(products);
    }

    @Override
    public ProductResponseDto findProductById(UUID productId) {
        Product product = productRepository.findById(productId).orElseThrow(() -> new RuntimeException("Product with ID " + productId + " not found."));
        return productMapper.toProductResponseDto(product);
    }

    @Override
    public ProductResponseDto findProductBySku(String sku) {
        Product product = productRepository.findBySku(sku).orElse(null);
        if (product == null) {
            throw new RuntimeException("Product with SKU " + sku + " not found.");
        }
        return productMapper.toProductResponseDto(product);
    }

    @Override
    public ProductResponseDto createProduct(ProductCreateDto product) {
        // check if same sku exists, if so send a custom exception
        if (productRepository.existsBySku(product.getSku())) {
            throw new RuntimeException("Product with SKU " + product.getSku() + " already exists.");
        }
        Product productEntity = productMapper.toProductEntity(product);
        Product savedProduct = productRepository.save(productEntity);
        return productMapper.toProductResponseDto(savedProduct);
    }

    @Override
    public ProductResponseDto updateProduct(UUID productId, ProductCreateDto updateDto) {
        Product existingProduct = productRepository.findById(productId).orElseThrow(() -> new RuntimeException("Product with ID " + productId + " not found."));
        // check if the sku is new and if it already exists in the database, if so send a custom exception
        if (!existingProduct.getSku().equals(updateDto.getSku()) && productRepository.existsBySku(updateDto.getSku())) {
            throw new RuntimeException("Product with SKU " + updateDto.getSku() + " already exists.");
        }
        productMapper.updateProductEntity(existingProduct, updateDto);
        Product updatedProduct = productRepository.save(existingProduct);
        return productMapper.toProductResponseDto(updatedProduct);
    }

    @Override
    public String deleteProduct(UUID productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new RuntimeException("Product with ID " + productId + " not found."));

        String productName = product.getName();

        productRepository.delete(product);

        return "Product '" + productName + "' has been deleted successfully.";
    }

    @Transactional
    @Override
    public void reserveStock(UUID orderId, List<OrderItemEvent> items) {

        for (OrderItemEvent item : items) {

            Product product = productRepository.findById(item.productId()).orElseThrow();

            if (product.getStock() < item.quantity()) {
                eventPublisher.publish(
                        RabbitMQConfig.STOCK_RESULT_ROUTING_KEY,
                        new StockResultEvent(orderId, false));

                throw new RuntimeException("Product: " + product.getName() + " has insufficient stock. " + "Available: " + product.getStock() + ". " + "Requested: " + item.quantity() + ". " + "id: " + product.getId());
            }

        }

        for (OrderItemEvent item : items) {

            Product product = productRepository.findById(item.productId()).orElseThrow();

            product.setStock(product.getStock() - item.quantity());

            productRepository.save(product);
        }

        eventPublisher.publish(
                RabbitMQConfig.STOCK_RESULT_ROUTING_KEY,
                new StockResultEvent(orderId, true));

    }

    @Override
    public void adjustStock(List<OrderItemEvent> items) {
        for (OrderItemEvent item : items) {

            Product product = productRepository.findById(item.productId()).orElseThrow();

            product.setStock(product.getStock() + item.quantity());

            productRepository.save(product);
        }
    }
}

