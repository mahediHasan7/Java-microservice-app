package org.mahedi.product.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.mahedi.product.dto.ProductCreateDto;
import org.mahedi.product.dto.ProductResponseDto;
import org.mahedi.product.entity.Product;
import org.mahedi.product.service.ProductService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;

    // GET /products
    @GetMapping({"", "/"})
    public ResponseEntity<List<ProductResponseDto>> getAllProducts() {
        List<ProductResponseDto> products = productService.findAllProducts();
        return ResponseEntity.ok().body(products);
    }

    // GET /products/{id}
    @GetMapping("/{id}")
    public ResponseEntity<ProductResponseDto> getProductById(@PathVariable UUID id) {
        return ResponseEntity.ok().body(productService.findProductById(id));
    }

    // GET /products/sku/{sku}
    @GetMapping("/sku/{sku}")
    public ResponseEntity<ProductResponseDto> getProductBySku(@PathVariable String sku) {
        return ResponseEntity.ok().body(productService.findProductBySku(sku));
    }

    // POST /products
    @PostMapping
    public ResponseEntity<ProductResponseDto> createProduct(@Valid @RequestBody ProductCreateDto product) {
        ProductResponseDto createdProduct = productService.createProduct(product);
        return ResponseEntity.ok().body(createdProduct);
    }

    // PUT /products/{id}
    @PutMapping("/{id}")
    public ResponseEntity<ProductResponseDto> updateProduct(@PathVariable UUID id, @Valid @RequestBody ProductCreateDto product) {
        ProductResponseDto updatedProduct = productService.updateProduct(id, product);
        return ResponseEntity.ok().body(updatedProduct);
    }

    // DELETE /products/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteProduct(@PathVariable UUID id) {
        String message = productService.deleteProduct(id);
        return ResponseEntity.ok(message);
    }

    // This method triggers when a RuntimeException is thrown in the controller methods
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<String> handleProductException(RuntimeException exception) {
        return ResponseEntity.badRequest().body(exception.getMessage());
    }
}
