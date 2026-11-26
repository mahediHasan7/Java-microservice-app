Use a mix of test types; you don’t need to make every test an end-to-end test.

### 1. Unit tests — business logic in isolation

Use mocks for repositories, Feign clients, Stripe, and event publishers. These should be the bulk of your tests.

- **User:** create user; reject duplicate email; encode password; update user; reject missing user or another user’s
  email; find by ID/email; load user details and authorities.
- **Product:** create/update/delete; find by ID/SKU; reject duplicate SKU; reserve stock successfully; reject
  insufficient stock without changing inventory; release stock.
- **Order:** calculate totals and item subtotals; reject insufficient product stock; save a pending order and publish
  its event; process stock/payment success and failure; process refund once.
- **Payment:** create checkout session; reject invalid amount/currency; ignore duplicate order events; handle
  paid/unpaid events idempotently; refund eligible payments and reject ineligible ones.
- **Notification:** render confirmation/cancellation templates; build the expected recipient, subject, and content.

### 2. Web/controller tests — HTTP behavior

Use MockMvc with service dependencies mocked. Check request/response behavior without starting databases or external
services.

- **User:** register, invalid email, duplicate email, get/update user, missing user, get user orders.
- **Product:** list/get/create/update/delete; invalid request; missing product; duplicate SKU.
- **Order:** create order, get by ID, list by user; invalid order body and service errors.
- **Payment:** get payment/checkout URL, refund, success/cancel routes, webhook responses.

### 3. Persistence integration tests — repository and database behavior

Test repositories and service/database wiring with H2 for speed, or Testcontainers PostgreSQL when you need confidence
against your production database.

- Verify entities save and load correctly, relationships work, and database uniqueness constraints prevent duplicate
  emails/SKUs/order payments.
- Verify order items and shipping addresses persist with their order.
- Verify payment lookups by order ID and Stripe session ID.

### 4. Security tests

Test authentication and authorization separately from business logic.

- Login succeeds and fails for incorrect credentials.
- JWT is issued and accepted; missing or invalid JWT is rejected.
- A user can access their own profile but not another user’s profile.
- Include a test confirming the principal format matches the `@PostAuthorize` expression.

### 5. Messaging and external-service tests

Mock these dependencies in unit tests; use Testcontainers only for a smaller set of real integration tests.

- **RabbitMQ:** event serialization/deserialization, routing, listener behavior, duplicate delivery/idempotency, and
  invalid message handling.
- **Feign clients:** request mapping and error/fallback behavior.
- **Stripe:** checkout success/failure, webhook handling, refund behavior. Don’t call Stripe’s real API in ordinary
  tests.
- **Resend/email:** verify the email request and provider-failure handling without sending real email.

### 6. End-to-end tests — a few important workflows

Run services and infrastructure together, ideally in a dedicated CI profile:

- Register → create order → reserve stock → pay → order confirmed.
- Payment failure → order fails → stock is released.
- Refund → payment refunded → order updated and stock handled as intended.

**Suggested order:** start with unit tests for User, Product, Order, and Payment; add controller and security tests
next; then persistence/messaging tests; finish with only a few end-to-end workflows. Test behaviors your code actually
implements, and treat missing features—such as refund/dispute notifications—as future tests once those flows exist.