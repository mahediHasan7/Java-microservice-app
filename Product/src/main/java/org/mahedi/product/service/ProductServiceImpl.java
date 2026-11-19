package org.mahedi.product.service;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.mahedi.product.dto.ProductCreateDto;
import org.mahedi.product.dto.ProductResponseDto;
import org.mahedi.product.entity.Product;
import org.mahedi.product.event.OrderItemEvent;
import org.mahedi.product.mapper.ProductMapper;
import org.mahedi.product.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {
    private final ProductRepository productRepository;
    private final ProductMapper productMapper;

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
    public ProductResponseDto updateProduct(UUID productId, ProductCreateDto product) {
        Product existingProduct = productRepository.findById(productId).orElseThrow(() -> new RuntimeException("Product with ID " + productId + " not found."));
        // check if the sku is being updated to a value that already exists for another product
        if (!existingProduct.getSku().equals(product.getSku()) && productRepository.existsBySku(product.getSku())) {
            throw new RuntimeException("Product with SKU " + product.getSku() + " already exists.");
        }
        productMapper.updateProductEntity(existingProduct, product);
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
    public boolean reserveStock(List<OrderItemEvent> items) {

        for (OrderItemEvent item : items) {

            Product product = productRepository.findById(item.getProductId()).orElseThrow();

            if (product.getStock() < item.getQuantity()) {
                return false;
            }
        }

        for (OrderItemEvent item : items) {

            Product product = productRepository.findById(item.getProductId()).orElseThrow();

            product.setStock( product.getStock() - item.getQuantity() );

            productRepository.save(product);
        }

        return true;
    }
}

