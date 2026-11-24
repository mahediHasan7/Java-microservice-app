package org.mahedi.product.bootstrap;

import lombok.RequiredArgsConstructor;
import org.mahedi.product.entity.Product;
import org.mahedi.product.repository.ProductRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class InitialProductSetup {

    private final ProductRepository productRepository;

    @EventListener(ApplicationReadyEvent.class)
    public void createDemoProducts() {

        if (productRepository.count() > 0) {
            return;
        }

        productRepository.saveAll(List.of(
                Product.builder()
                        .name("Laptop")
                        .price(99999L)
                        .description("Business laptop")
                        .sku("LP-1001")
                        .stock(25)
                        .imageUrl("laptop.jpg")
                        .build(),

                Product.builder()
                        .name("Smartphone")
                        .price(69999L)
                        .description("Android smartphone")
                        .sku("SP-1002")
                        .stock(40)
                        .imageUrl("smartphone.jpg")
                        .build(),

                Product.builder()
                        .name("Headphones")
                        .price(14999L)
                        .description("Wireless headphones")
                        .sku("HP-1003")
                        .stock(60)
                        .imageUrl("headphones.jpg")
                        .build(),

                Product.builder()
                        .name("Keyboard")
                        .price(8999L)
                        .description("Mechanical keyboard")
                        .sku("KB-1004")
                        .stock(35)
                        .imageUrl("keyboard.jpg")
                        .build(),

                Product.builder()
                        .name("Monitor")
                        .price(39999L)
                        .description("27-inch 4K monitor")
                        .sku("MN-1005")
                        .stock(15)
                        .imageUrl("monitor.jpg")
                        .build()
        ));
    }
}