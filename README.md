# 🛒 Checkout Cart Service (Legacy)

## Project Overview

This is a **legacy checkout/cart microservice** for an e-commerce platform. It was built over time by multiple developers without proper refactoring, resulting in realistic technical debt and design problems.

The system is **functional** — all endpoints work, the database initializes with sample data, and Swagger documentation is accessible — but the codebase intentionally contains architectural issues that mirror what you'd find in real-world legacy systems.

### Tech Stack

- **Java 17+**
- **Spring Boot**
- **Maven**
- **Spring Web + Spring Data JPA**
- **H2 in-memory database**
- **OpenAPI / Swagger** (springdoc-openapi)
- **JUnit 5** (basic tests)

---

## 🏗️ Architecture Issues

The project follows a layered architecture (`controller → service → repository`), but with intentional violations:

### God Class: `CheckoutService`

`CheckoutService` handles **everything**: cart CRUD, subtotal calculation, discount application, address lookup via external API, shipping calculation, and full checkout orchestration. It has too many responsibilities and should be split into multiple focused services.

### Mixed Responsibilities in Controller

`CheckoutController` contains **business logic that belongs in the service layer**:
- Subtotal calculation is done inline in `getCart()` and `addItem()` endpoints
- Direct `CartRepository` injection bypasses the service layer (`getAllCarts()` endpoint)

### Duplicated Logic

The subtotal calculation (`sum of price * quantity`) appears in **at least 4 places**:
1. `CheckoutService.calculateSubtotal()`
2. `CheckoutService.getShipping()` — inline copy
3. `CheckoutService.checkout()` — inline copy
4. `CheckoutController.getCart()` — inline copy in controller

The shipping logic (same state → R$10, different state → R$20, free if ≥ R$200) is also duplicated:
1. `CheckoutService.calculateShipping()` — proper method
2. `CheckoutService.checkout()` — duplicated inline with a **subtle difference** (uses `subtotal - discount` for the R$200 threshold instead of just `subtotal`)

### Unused/Underused Client

`ViaCepClient` exists as a proper client abstraction, but `CheckoutService` **calls the ViaCEP API directly** using `RestTemplate` instead of using the client. The client is injected but never called — classic legacy dead code.

---

## 📋 Business Rules

### Subtotal Calculation

```
subtotal = Σ (unitPrice × quantity) for each item in cart
```

### Discount Rules (Hardcoded)

| Coupon     | Discount |
|------------|----------|
| `PROMO10`  | 10% off  |
| `PROMO20`  | 20% off  |
| anything else | 0%   |

⚠️ Discount logic is hardcoded in `CheckoutService.applyDiscount()`. No database, no external config, no strategy pattern.

### Shipping Rules (Hardcoded)

| Condition                    | Shipping Cost |
|------------------------------|---------------|
| Subtotal ≥ R$200             | **Free** (R$0) |
| Same state as store (SP)     | R$10.00       |
| Different state              | R$20.00       |

⚠️ The store state (`SP`) is hardcoded as a constant.

### Cart Rules

- **Add item**: If the product already exists in the cart, its quantity is **increased** (not duplicated)
- **Update quantity**: If new quantity ≤ 0, the item is **removed**
- **Remove item**: Removes by `productId`

---

## 🌍 External Integration: ViaCEP

The system integrates with [ViaCEP](https://viacep.com.br/) for address lookup by Brazilian postal code (CEP).

**Endpoint:** `GET https://viacep.com.br/ws/{cep}/json/`

### Limitations

- ❌ **No timeout configuration** — RestTemplate uses defaults
- ❌ **No retry mechanism** — single call, fails silently
- ❌ **No circuit breaker** — if ViaCEP is down, every request fails
- ❌ **Minimal error handling** — generic exception with no useful context
- ❌ **Client class exists but is not used** — API is called directly in the service

---

## 🌐 API Endpoints

| Method   | Path                                | Description                |
|----------|-------------------------------------|----------------------------|
| `POST`   | `/checkout`                         | Create a new cart          |
| `GET`    | `/checkout/{id}`                    | Get cart with subtotal     |
| `GET`    | `/checkout/{id}?coupon=X&cep=Y`     | Full checkout calculation  |
| `POST`   | `/checkout/{id}/items`              | Add item to cart           |
| `PUT`    | `/checkout/{id}/items/{productId}`  | Update item quantity       |
| `DELETE` | `/checkout/{id}/items/{productId}`  | Remove item from cart      |
| `GET`    | `/address/{cep}`                    | Lookup address by CEP      |
| `GET`    | `/checkout/{id}/shipping?cep={cep}` | Calculate shipping         |

### Swagger UI

Access at: **http://localhost:8080/swagger-ui.html**

### H2 Console

Access at: **http://localhost:8080/h2-console**
- JDBC URL: `jdbc:h2:mem:checkoutdb`
- Username: `sa`
- Password: *(empty)*

---

## 🗄️ Database

H2 in-memory database, auto-created on startup with sample data:

**Pre-loaded cart (ID: 1) with items:**

| Product ID | Name              | Unit Price | Quantity |
|-----------|-------------------|------------|----------|
| PROD-001  | Camiseta Básica   | R$49.90    | 2        |
| PROD-002  | Calça Jeans       | R$129.90   | 1        |
| PROD-003  | Tênis Esportivo   | R$199.90   | 1        |

---

## 📘 Example Scenarios

### 1. Basic Checkout Flow

```bash
# Create a new cart
curl -X POST http://localhost:8080/checkout

# Add item
curl -X POST http://localhost:8080/checkout/1/items \
  -H "Content-Type: application/json" \
  -d '{"productId":"PROD-100","name":"Mouse Gamer","unitPrice":89.90,"quantity":1}'

# Get cart with subtotal
curl http://localhost:8080/checkout/1
```

### 2. Checkout with Discount

```bash
# Full checkout with PROMO10 coupon and shipping to São Paulo
curl "http://localhost:8080/checkout/1?coupon=PROMO10&cep=01001000"
```

Expected behavior with pre-loaded data:
- Subtotal: R$429.60 (49.90×2 + 129.90 + 199.90)
- Discount (10%): R$42.96
- Shipping: R$0 (free, subtotal > R$200)
- Total: R$386.64

### 3. Shipping Calculation

```bash
# Same state (SP) - R$10 shipping (if subtotal < R$200)
curl "http://localhost:8080/checkout/1/shipping?cep=01001000"

# Different state (RJ) - R$20 shipping (if subtotal < R$200)
curl "http://localhost:8080/checkout/1/shipping?cep=20040020"
```

### 4. Address Lookup

```bash
curl http://localhost:8080/address/01001000
```

---

## 🚨 Known Problems / Technical Debt

| # | Problem                               | Location                                      |
|---|---------------------------------------|-----------------------------------------------|
| 1 | **God class**                         | `CheckoutService` handles everything           |
| 2 | **Duplicated subtotal calculation**    | Service (3 places) + Controller (1 place)      |
| 3 | **Duplicated shipping logic**         | `calculateShipping()` vs inline in `checkout()`|
| 4 | **Business logic in controller**      | `getCart()` and `addItem()` compute subtotal    |
| 5 | **Direct repo access from controller**| `getAllCarts()` bypasses service                |
| 6 | **Unused client class**               | `ViaCepClient` injected but never called        |
| 7 | **No input validation**               | No `@Valid`, no null checks on request fields   |
| 8 | **Hardcoded discount logic**          | Coupon codes hardcoded in if/else               |
| 9 | **Hardcoded store state**             | `STORE_STATE = "SP"` as a constant              |
| 10| **No timeout on external API**        | RestTemplate has no timeout config              |
| 11| **No retry on external API**          | Single call, fails permanently                  |
| 12| **Inconsistent error handling**       | Mix of try/catch, generic exceptions, 500s      |
| 13| **Inconsistent logging**              | Mixed levels, missing context, string concat     |
| 14| **Subtle shipping bug**              | `checkout()` uses `subtotal-discount` for free shipping threshold, but `calculateShipping()` uses raw `subtotal` |
| 15| **No Lombok**                         | Verbose getters/setters everywhere              |
| 16| **Inner DTO class**                   | `CartItemResponse` is nested inside `CheckoutResponse` |
| 17| **Weak test coverage**                | Only happy-path tests, no integration tests     |

---

## 🔥 Exercise Hooks (Refactoring Challenges)

These are suggested improvements for learning or interview exercises:

### 1. Refactor the God Class
Extract `CheckoutService` into focused services:
- `CartService` — cart CRUD
- `PricingService` — subtotal + discount
- `ShippingService` — shipping calculation
- `AddressService` — ViaCEP integration

### 2. Extract Discount Logic
Replace hardcoded if/else with a **Strategy Pattern** or database-driven coupon system.

### 3. Eliminate Subtotal Duplication
Ensure subtotal is calculated in exactly one place and reused everywhere.

### 4. Fix Shipping Logic Inconsistency
The `checkout()` method uses `subtotal - discount` to check free shipping, while `calculateShipping()` uses raw `subtotal`. Decide which is correct and make it consistent.

### 5. Use the ViaCepClient Properly
Route all ViaCEP calls through `ViaCepClient` instead of calling `RestTemplate` directly in the service.

### 6. Add Timeout and Retry to External API
Configure `RestTemplate` with connection/read timeouts and add retry logic (e.g., Spring Retry or Resilience4j).

### 7. Improve Validation
Add `@Valid` annotations, DTO validation with Bean Validation (`@NotNull`, `@Min`, etc.), and proper error responses.

### 8. Remove Business Logic from Controller
Move all subtotal calculations and response building to the service layer.

### 9. Improve Error Handling
Replace `GenericException` with specific exceptions and add a `@ControllerAdvice` global exception handler.

### 10. Improve Test Coverage
Add unit tests with mocks, integration tests, edge case tests, and negative tests.

---

## 🚀 Running the Project

```bash
# Build
./mvnw clean package

# Run
./mvnw spring-boot:run

# Run tests
./mvnw test
```

The application starts on **http://localhost:8080**.

---

## 📁 Project Structure

```
src/main/java/com/izanami/management_checkout_cart/
├── ManagementCheckoutCartApplication.java
├── client/
│   └── ViaCepClient.java              # Exists but unused (legacy debt)
├── config/
│   ├── AppConfig.java                  # RestTemplate bean (no timeout)
│   └── SwaggerConfig.java             # OpenAPI configuration
├── controller/
│   └── CheckoutController.java        # Has business logic leaking in
├── dto/
│   ├── AddressResponse.java           # ViaCEP response mapping
│   ├── CartItemRequest.java           # Add item request body
│   ├── CheckoutResponse.java          # Full checkout response (has inner class)
│   └── ShippingResponse.java          # Shipping calculation response
├── entity/
│   ├── Cart.java                       # JPA entity
│   └── CartItem.java                   # JPA entity
├── exception/
│   ├── CartNotFoundException.java      # Specific exception
│   └── GenericException.java           # Catch-all (bad practice)
├── repository/
│   ├── CartItemRepository.java         # JPA repository
│   └── CartRepository.java            # JPA repository
└── service/
    └── CheckoutService.java           # GOD CLASS - too many responsibilities
```
