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

# Test organization for a Spring Boot microservices showcase

## Core rules

1. **Each service owns its tests.** Tests live in `src/test` of that service, not in a shared "tests" project.
2. **Mirror the main package structure.** `service/PaymentService` is tested by `service/PaymentServiceTest`, which
   makes tests easy to find.
3. **Separate fast tests from slow ones by name.**

- `*Test` is a unit or slice test, with no Docker and no real infrastructure.
- `*IT` is an integration test that uses Testcontainers or a real DB. It runs under Maven Failsafe.

4. **Test behavior, not plumbing.** Skip tests for getters, DTOs, config classes, and simple mappers.

## Folder structure (using payment as the template)

```
payment-service/
├── pom.xml
└── src/
    ├── main/java/org/mahedi/payment/
    │   ├── controller/
    │   ├── service/
    │   ├── repository/
    │   ├── mapper/
    │   ├── client/            (Feign)
    │   └── messaging/         (Rabbit listeners/publishers)
    └── test/
        ├── java/org/mahedi/payment/
        │   ├── service/
        │   │   └── PaymentServiceTest.java        ← unit, Mockito
        │   ├── controller/
        │   │   └── PaymentControllerTest.java     ← @WebMvcTest
        │   ├── messaging/
        │   │   ├── OrderEventListenerTest.java    ← unit, call listener method directly
        │   │   └── PaymentMessagingIT.java        ← Testcontainers RabbitMQ (one only)
        │   ├── repository/
        │   │   └── PaymentRepositoryIT.java       ← @DataJpaTest + Testcontainers Postgres
        │   └── support/
        │       ├── PaymentTestData.java           ← builders/factories for test objects
        │       └── AbstractIntegrationTest.java   ← shared container config
        └── resources/
            ├── application-test.yml
            └── fixtures/                          ← sample JSON payloads (webhooks, events)
```

Every other service follows the same pattern: `user-service`, `product-service`, `order-service`, and
`notification-service` each get the same `service/`, `controller/`, `repository/`, `messaging/`, and `support/` folders,
but only the ones they need.

An optional root-level `e2e/` folder or Maven module can hold one or two full-flow tests. The folder can contain a
`docker-compose.yml` and a script that runs the happy path.

## What to build (showcase scope)

Skip the exhaustive list you were given. Aim for about 20–25 test classes total, concentrated where the interesting
logic is.

| Service                    | Keep                                                                                                                                                                                    | Skip                                                      |
|----------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------|
| **Order** (most important) | `OrderServiceTest` (totals, stock failure, pending save + event publish, payment success/failure); `OrderControllerTest` (create, invalid body); `PaymentResultListenerTest`            | Mapper tests, list endpoints                              |
| **Payment**                | `PaymentServiceTest` (checkout, invalid amount, duplicate event idempotency, refund rules); `OrderEventListenerTest`; `PaymentControllerTest` (webhook + refund); `PaymentRepositoryIT` | Success/cancel redirect routes                            |
| **Product**                | `ProductServiceTest` (reserve stock, insufficient stock leaves inventory unchanged, release stock, duplicate SKU)                                                                       | Full CRUD controller tests; one controller test is enough |
| **User**                   | `UserServiceTest` (duplicate email, password encoding); `SecurityTest` (valid/missing/invalid JWT, own profile vs another user's profile, the `@PostAuthorize` principal check)         | Update/find variations                                    |
| **Notification**           | `NotificationServiceTest` (template rendering, recipient/subject); listener test                                                                                                        | Provider-failure edge cases                               |
| **Cross-service**          | 1 RabbitMQ IT, 1 repository IT with Testcontainers, 1 E2E happy path (optional)                                                                                                         | Everything else                                           |

The tests worth showing in an interview are idempotent event handling, stock rollback on payment failure, and
authorization. They show that you understand distributed-system pitfalls, which matters more than line coverage.

## How each test type is written

**Unit tests** use plain JUnit 5 and Mockito, with no Spring context:

```java

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    @Mock
    PaymentRepository repository;
    @Mock
    StripeGateway stripe;
    @InjectMocks
    PaymentService service;

    @Test
    void handleOrderCreated_duplicateEvent_isIgnored() { ...}
}
```

**Controller tests** use `@WebMvcTest(PaymentController.class)` with `MockMvc`. Mock the service with `@MockitoBean` (
Spring Boot 3.4+) or `@MockBean` (older versions).

**Messaging**: test listeners as ordinary methods with mocked collaborators. Keep one real RabbitMQ test using
`RabbitMQContainer` that publishes an event and asserts the listener's effect.

**Feign clients**: mock them in unit tests. Don't write separate Feign tests unless you add WireMock, which is optional.

**Mappers**: if you use MapStruct, skip dedicated tests, because service tests already exercise them.

**Test data**: put object builders in `support/` (e.g., `OrderTestData.anOrder()`) so tests stay short and readable.

## Maven setup

Run fast and slow tests separately in each service's `pom.xml`:

```xml

<build>
    <plugins>
        <plugin>
            <artifactId>maven-surefire-plugin</artifactId> <!-- runs *Test -->
        </plugin>
        <plugin>
            <artifactId>maven-failsafe-plugin</artifactId> <!-- runs *IT -->
            <executions>
                <execution>
                    <goals>
                        <goal>integration-test</goal>
                        <goal>verify</goal>
                    </goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

- `mvn test` runs only fast tests.
- `mvn verify` runs everything, including the `*IT` tests that need Docker.

Dependencies: `spring-boot-starter-test`, `spring-security-test` (user service), and for ITs `testcontainers`,
`postgresql`/`rabbitmq` modules, and `spring-boot-testcontainers`.

## Conventions

- **Naming**: `methodName_condition_expectedResult`, or `shouldRejectDuplicateEmail`. Pick one and stay consistent.
- **Structure**: Arrange / Act / Assert (or Given / When / Then) with a blank line between sections.
- **One behavior per test.**
- **Never call real Stripe or real email providers.**

## Showcase extras

- Add a **"Testing Strategy"** section to your README with a short table of the test types above and the commands
  `mvn test` / `mvn verify`.
- Add a **GitHub Actions** workflow that runs `mvn verify` per service. A green CI badge looks good to interviewers.
- Add **JaCoCo** only if you want a coverage badge. Don't chase a number.

## Suggested build order

1. `OrderServiceTest` and `PaymentServiceTest`
2. `ProductServiceTest` (stock rules)
3. Controller tests for order and payment
4. User `SecurityTest`
5. `PaymentRepositoryIT`
6. One RabbitMQ IT
7. README and CI

If you want, I can write one complete example (for instance `PaymentServiceTest` with the idempotency case) so you can
copy the style across the other services.

////////////////////////

You do need a suffix, but it's short: `Test` for fast tests and `IT` for integration tests. The suffix isn't just a
label, because Maven uses it to decide which plugin runs the file.

| Suffix                | Picked up by | Runs with    |
|-----------------------|--------------|--------------|
| `PaymentServiceTest`  | Surefire     | `mvn test`   |
| `PaymentRepositoryIT` | Failsafe     | `mvn verify` |

Without the `IT` suffix, a Testcontainers test would run in `mvn test` and fail on any machine without Docker.

**Avoid `IntegrationTest` as a suffix.** A name like `PaymentIntegrationTest` ends in `Test`, so Surefire picks it up as
a fast test. If you prefer that wording, use `PaymentIT` or `PaymentRepositoryIT` instead.

**You don't need a separate `unit/` or `integration/` folder.** The package already tells readers what's being tested (
`service/`, `controller/`, `repository/`, `messaging/`), and the suffix tells them how. A structure like
`test/unit/service/...` and `test/integration/...` duplicates the main package tree and makes tests harder to find.

**Naming:**

- `PaymentServiceTest` is a unit test with Mockito.
- `PaymentControllerTest` is a `@WebMvcTest` slice test. It's still fast, so it keeps the `Test` suffix.
- `PaymentRepositoryIT` is a database test with Testcontainers.
- `PaymentMessagingIT` is a RabbitMQ test with Testcontainers.