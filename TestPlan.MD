# Various test types in Spring Boot

`@ExtendWith(MockitoExtension.class)`  
Pure unit test, no Spring context. Use when mocking dependencies with @Mock and testing a single service/class.

`@WebMvcTest(OrderController.class)`  
Controller slice test. Loads only MVC components (controller, validation, Jackson, security). Use to test endpoints with
MockMvc.

`@DataJpaTest`  
Repository test. Loads JPA, entities, repositories, embedded/test DB. Use to test queries and persistence.

`@SpringBootTest`  
Full integration test. Loads the entire Spring application (controller + service + repo + security + messaging). Use
when testing multiple layers working together.

---

# various annotations in Spring Boot testing

`@Mock`
Creates a Mockito mock and does not register it as a Spring bean. Lives only in the test class.

`@MockitoBean`
Creates a Mockito mock and registers it as a Spring bean.
Real methods do not execute, and unstubbed calls return Mockito default values (null, false, 0, empty collections,
etc.).

`@MockitoSpyBean`
Creates a Mockito spy and registers it as a Spring bean.
The real bean is used, so real methods execute by default, but specific methods can be stubbed or verified.

``

# Test organization and folder structure

## Project test layout

The project follows Maven's standard test layout. Tests belong in each microservice module under:

```text
<microservice>/
└── src/
    └── test/
        ├── java/
        │   └── org/mahedi/<package>/
        │       ├── controller/       # MVC slice and HTTP integration tests
        │       ├── service/          # Mockito unit tests
        │       ├── repository/       # JPA repository tests
        │       ├── messaging/        # RabbitMQ listener and messaging tests
        │       └── ...               # Module-specific application tests
        └── resources/
            └── application-test.properties
```

Test names should use the same package structure as the production code they exercise. JUnit test classes are named
`*Test` for unit/slice tests and `*IT` for integration tests that start containers or exercise multiple application
layers.

## Microservice test plan

### Product

**Unit tests**

- `src/test/java/org/mahedi/product/service/ProductServiceTest.java`
    - Lists products and maps repository entities.
    - Finds products by ID, including missing-product behavior.
    - Creates and updates products, including duplicate SKU validation.
    - Reserves stock for sufficient and insufficient quantities.
    - Publishes successful and unsuccessful stock-result events.
    - Releases stock and handles missing products.

- `src/test/java/org/mahedi/product/controller/ProductControllerTest.java`
    - Tests product list and get-by-ID endpoints.
    - Tests valid and invalid create requests.
    - Tests valid update requests.
    - Uses `MockMvc` and mocks `ProductService`.

**Integration tests**

- `src/test/java/org/mahedi/product/controller/ProductApiIT.java`
    - Uses MockMvc, PostgreSQL, and RabbitMQ containers.
    - Performs create, get, update, and duplicate-SKU operations through the real
      HTTP/controller/service/mapper/repository stack.

- `src/test/java/org/mahedi/product/messaging/ProductMessagingIT.java`
    - Uses PostgreSQL and RabbitMQ containers.
    - Verifies order-created events reserve or reject stock.
    - Verifies stock-adjustment events restore released stock.
    - Verifies published stock-result events contain the correct order ID and success status.

### Order

**Unit tests**

- `src/test/java/org/mahedi/order/service/OrderServiceTest.java`
    - Creates pending orders and publishes order-created events.
    - Rejects orders with insufficient product stock.
    - Processes successful and failed stock reservations.
    - Stores checkout URLs and transitions payment states.
    - Processes payment success, failure, and refund events.
    - Ignores duplicate refund events.

- `src/test/java/org/mahedi/order/controller/OrderControllerTest.java`
    - Tests order creation and get-by-ID HTTP behavior.
    - Tests invalid request bodies and service exceptions.
    - Uses `MockMvc` with mocked order and JWT claim services.

- `src/test/java/org/mahedi/order/messaging/listener/PaymentEventListenerTest.java`
    - Tests routing for payment session-created, succeeded, failed, and refunded events.
    - Tests unknown routing keys and malformed JSON.
    - Verifies the order service is not called for invalid events.

**Repository test**

- `src/test/java/org/mahedi/order/repository/OrderRepositoryIT.java`
    - Uses a PostgreSQL Testcontainer with `@DataJpaTest`.
    - Verifies order, order-item, and shipping-address persistence.
    - Verifies filtering orders by user ID.

**Messaging integration tests**

- `src/test/java/org/mahedi/order/messaging/OrderMessagingIT.java`
    - Uses a real RabbitMQ container.
    - Verifies payment-success and stock-result events reach the correct order-service methods.
    - Verifies malformed payment events are dead-lettered and do not reach the order service.

### Payment

**Integration test**

- `src/test/java/org/mahedi/payment/PaymentFlowIT.java`
    - Uses PostgreSQL and RabbitMQ containers plus a mocked Stripe client.
    - Tests payment-request events, Stripe checkout-session creation, persistence, and session-created events.
    - Tests duplicate payment-request idempotency.
    - Tests Stripe failure and payment-failed event publication.
    - Tests valid Stripe webhook handling, duplicate webhook handling, and invalid webhook signatures.
    - Tests successful and idempotent refunds, including the payment-not-succeeded rejection path.

### User

**Integration test**

- `src/test/java/org/mahedi/user/UserControllerIntegrationTest.java`
    - Uses `@SpringBootTest`, MockMvc, PostgreSQL Testcontainers, and the test profile.
    - Creates a user and verifies persistence and the password-exclusion response.
    - Gets user details with simulated authentication.
    - Updates user details and verifies the updated database-backed response.

