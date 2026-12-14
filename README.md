# Corporate Loan Lab (React + Bootstrap + 4 Spring Boot Services + PostgreSQL)

Clean microservices learning workspace with:
- **`frontend/`**: Simple React.js + Bootstrap 5 UI (`http://localhost:5173`)
- **`docker-compose.yml`**: PostgreSQL 16 with 4 isolated databases (`onboarding_db`, `limit_db`, `disbursement_db`, `payment_db`)
- **4 Independent Spring Boot Services** (created separately via Spring Initializr):
  1. `onboarding-service` (`8081` / `onboarding_db`)
  2. `limit-service` (`8082` / `limit_db`)
  3. `disbursement-service` (`8083` / `disbursement_db`)
  4. `payment-service` (`8084` / `payment_db`)

---

## 1. Start PostgreSQL (Docker)

```bash
colima start
docker compose up -d
```

## 2. Start React Frontend

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`.

---

## API Contracts Expected by `frontend/`

*(Add `@CrossOrigin(origins = "http://localhost:5173")` on each Spring Boot `@RestController`.)*

### 1. `onboarding-service` (`http://localhost:8081`)
- `GET /api/users` -> `[{ corpId, companyName, email, sanctionedLimitCr }]`
- `POST /api/users` -> `{ corpId, companyName, email, sanctionedLimitCr }`

### 2. `limit-service` (`http://localhost:8082`)
- `GET /api/limits` -> `[{ corpId, companyName, sanctionedLimitCr, availableLimitCr }]`
- `POST /api/limits/{corpId}/deduct?amount=100` -> `{ approved, corpId, availableLimitCr, message }`
- `POST /api/limits/{corpId}/race?amount=100&threads=10` -> `{ oversold, message }`
- `POST /api/limits/reset`

### 3. `disbursement-service` (`http://localhost:8083`)
- `GET /api/disbursements` -> `[{ orderId, corpId, amountCr, status, message, createdAt }]`
- `POST /api/disbursements?corpId=CORP-001&amount=100` -> `{ orderId, corpId, amountCr, status, message }`
- `POST /api/disbursements/burst?corpId=CORP-001&amount=100&count=10`

### 4. `payment-service` (`http://localhost:8084`)
- `GET /api/payments/status` -> `{ forceFail, delayMs }`
- `POST /api/payments/toggle-fail` -> `{ forceFail }`
- `POST /api/payments/delay?ms=5000` -> `{ delayMs }`
- `GET /api/payments/history` -> `[{ txnId, corpId, amountCr, status, createdAt }]`
