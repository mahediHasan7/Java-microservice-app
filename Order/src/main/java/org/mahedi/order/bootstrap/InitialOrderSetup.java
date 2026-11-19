//package org.mahedi.order.bootstrap;
//
//import lombok.RequiredArgsConstructor;
//import org.mahedi.product.entity.Product;
//import org.mahedi.product.repository.ProductRepository;
//import org.springframework.boot.context.event.ApplicationReadyEvent;
//import org.springframework.context.event.EventListener;
//import org.springframework.stereotype.Component;
//
//import java.util.List;
//
//@Component
//@RequiredArgsConstructor
//public class InitialOrderSetup {
//
//    private final ProductRepository productRepository;
//
//    @EventListener(ApplicationReadyEvent.class)
//    public void createDemoProducts() {
//
//        if (productRepository.count() > 0) {
//            return;
//        }
//
//        productRepository.saveAll(List.of(
//                Product.builder()
//                        .name("Laptop")
//                        .price(999.99)
//                        .description("Business laptop")
//                        .sku("LP-1001")
//                        .stock(25)
//                        .imageUrl("laptop.jpg")
//                        .build(),
//
//                Product.builder()
//                        .name("Smartphone")
//                        .price(699.99)
//                        .description("Android smartphone")
//                        .sku("SP-1002")
//                        .stock(40)
//                        .imageUrl("smartphone.jpg")
//                        .build(),
//
//                Product.builder()
//                        .name("Headphones")
//                        .price(149.99)
//                        .description("Wireless headphones")
//                        .sku("HP-1003")
//                        .stock(60)
//                        .imageUrl("headphones.jpg")
//                        .build(),
//
//                Product.builder()
//                        .name("Keyboard")
//                        .price(89.99)
//                        .description("Mechanical keyboard")
//                        .sku("KB-1004")
//                        .stock(35)
//                        .imageUrl("keyboard.jpg")
//                        .build(),
//
//                Product.builder()
//                        .name("Monitor")
//                        .price(399.99)
//                        .description("27-inch 4K monitor")
//                        .sku("MN-1005")
//                        .stock(15)
//                        .imageUrl("monitor.jpg")
//                        .build()
//        ));
//    }
//}