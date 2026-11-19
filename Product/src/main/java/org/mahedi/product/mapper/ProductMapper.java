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
        existingProduct.setName(updatedProduct.getName());
        existingProduct.setSku(updatedProduct.getSku());
        existingProduct.setPrice(updatedProduct.getPrice());
        existingProduct.setStock(updatedProduct.getStock());
        existingProduct.setDescription(updatedProduct.getDescription());
        existingProduct.setImageUrl(updatedProduct.getImageUrl());
    }
}
