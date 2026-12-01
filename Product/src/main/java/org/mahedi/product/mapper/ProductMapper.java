package org.mahedi.product.mapper;

import org.mahedi.product.dto.ProductCreateDto;
import org.mahedi.product.dto.ProductResponseDto;
import org.mahedi.product.entity.Product;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ProductMapper {
    private final ModelMapper modelMapper;

    public ProductMapper() {
        modelMapper = new ModelMapper();
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
    }

    public ProductResponseDto toProductResponseDto(Product product) {
        return modelMapper.map(product, ProductResponseDto.class);
    }


    public List<ProductResponseDto> toProductResponseDtoList(List<Product> products) {
        return products.stream()
                .map(this::toProductResponseDto)
                .toList();
    }

    public Product toProductEntity(ProductCreateDto product) {
        return modelMapper.map(product, Product.class);
    }

    // update existing product entity with new values from ProductCreateDto
    public void updateProductEntity(Product existingProduct, ProductCreateDto updatedProduct) {
        existingProduct.setName(updatedProduct.getName() != null ? updatedProduct.getName() : existingProduct.getName());
        existingProduct.setSku(updatedProduct.getSku() != null ? updatedProduct.getSku() : existingProduct.getSku());
        existingProduct.setPrice(updatedProduct.getPrice() != null ? updatedProduct.getPrice() : existingProduct.getPrice());
        existingProduct.setStock(updatedProduct.getStock() != null ? updatedProduct.getStock() : existingProduct.getStock());
        existingProduct.setDescription(updatedProduct.getDescription() != null ? updatedProduct.getDescription() : existingProduct.getDescription());
        existingProduct.setImageUrl(updatedProduct.getImageUrl() != null ? updatedProduct.getImageUrl() : existingProduct.getImageUrl());
    }
}
