# Rider Foods

Rider Foods is a food-delivery ecosystem preview with separate Customer, Rider Partner, and Admin experiences. The responsive React web app hosts the existing portals, the Expo React Native app provides native customer/rider registration, and the Java API is being migrated to Spring Boot with MySQL persistence.

The first persisted vertical slice is account registration: the mobile app submits a customer or rider profile to Spring Boot, which validates and saves it in MySQL. SMS verification, login, third-party order ingestion, and identity verification are not implemented as live services.

## Run locally

Requirements: Node.js 20+, JDK 21+, Maven 3.9+, and Docker Desktop with Docker Compose.

1. Start the local MySQL database from the project root:

   ```powershell
   Copy-Item .env.example .env
   # Edit .env and replace both sample passwords.
   docker compose up -d mysql
   ```

   The database port is published only on `127.0.0.1`. The named Docker volume keeps local database data between restarts.

2. Start the Spring Boot API in another terminal:

   ```powershell
   cd backend
   $env:SPRING_DATASOURCE_URL = "jdbc:mysql://127.0.0.1:3306/rider_foods"
   $env:SPRING_DATASOURCE_USERNAME = "riderfoods"
   $mysqlPasswordLine = Get-Content ..\.env | Where-Object { $_.StartsWith("MYSQL_PASSWORD=") } | Select-Object -First 1
   if (-not $mysqlPasswordLine) { throw "Set MYSQL_PASSWORD in the project-root .env file." }
   $env:SPRING_DATASOURCE_PASSWORD = $mysqlPasswordLine.Substring("MYSQL_PASSWORD=".Length)
   mvn test
   mvn spring-boot:run
   ```

   Flyway creates the account table on startup. The API binds to `127.0.0.1:8080` by default.

3. Run the existing React web portals in another terminal:

   ```powershell
   cd frontend
   npm install
   npm run dev
   ```

4. Start the native app:

   ```powershell
   cd mobile
   Copy-Item .env.example .env
   npm install
   npm run start
   ```

   The mobile API URL defaults to `http://10.0.2.2:8080` for an Android emulator and `http://localhost:8080` for iOS Simulator or web. For a physical device, set `EXPO_PUBLIC_API_URL` in `mobile\.env` to your computer's LAN IP, set `$env:SERVER_ADDRESS = "0.0.0.0"` before starting the API, and allow access only on a trusted local network with the firewall enabled.

## Portals and backend packages

The existing React/Vite frontend hosts distinct role-based portals:

- `/customer`: restaurant discovery, menus, checkout, and order history
- `/customer/orders`: customer order tracking and history
- `/home`, `/deliveries`, `/earnings`, `/profile`: rider partner portal
- `/login`, `/register`, `/onboarding`: rider demo authentication and identity-onboarding preview
- `/admin`, `/admin/orders`, `/admin/restaurants`, `/admin/riders`, `/admin/customers`, `/admin/payments`, `/admin/reports`: operations portal
- `/apps`: portal selector

These are separate experiences/routes inside the existing React web app, not independently deployed frontend projects. The Expo app lives in `mobile\` and currently implements the native customer/rider registration entry flow.

The Spring Boot API and compatibility routes live under `backend\src\main\java\com\riderfoods`:

- `api`: Spring configuration, API errors, and a servlet bridge to the existing demo router
- `auth`: persisted account registration plus legacy demo OTP/session actions
- `rider`: rider profile, availability, and persisted demo state
- `jobs`: delivery offer actions and job model
- `marketplace`: customer demo OTP sessions, restaurant catalog, orders, and admin preview endpoints

## API

- `GET /api/health`
- `POST /api/auth/register` with JSON `{ "name": "Asha Kumar", "phone": "9876543210", "role": "RIDER" }`; accepts `RIDER` or `CUSTOMER`, returns HTTP 201 and a `PENDING_VERIFICATION` account saved in MySQL
- `GET /api/auth/session`
- `POST /api/auth/request-code` with `intent=register|login`, `phone`, and `name` for registration; returns a visible demo code instead of sending SMS
- `POST /api/auth/verify-code` with `intent`, `phone`, and `code`; establishes an HttpOnly, SameSite session cookie
- `POST /api/auth/complete-demo-kyc` marks the preview onboarding step complete without verifying identity
- `POST /api/auth/logout`
- `GET /api/rider/profile`
- `GET /api/rider/jobs?filter=available|active|completed`
- `POST /api/rider/availability` with `online=true|false`
- `POST /api/rider/jobs/{id}/accept`
- `POST /api/rider/jobs/{id}/decline`
- `POST /api/rider/jobs/{id}/status` with `status=PICKED_UP|DELIVERED`
- `GET /api/customer/auth/session`
- `POST /api/customer/auth/request-code` with `intent=register|login`, `phone`, and `name` for registration; returns a visible demo code
- `POST /api/customer/auth/verify-code` with `intent`, `phone`, and `code`; establishes an HttpOnly, SameSite customer session cookie
- `POST /api/customer/auth/logout`
- `GET /api/customer/restaurants`
- `GET /api/customer/orders` (customer session required)
- `POST /api/customer/orders` with `restaurantId`, `items` (`menu-item-id:quantity` comma-separated), and `address`
- `GET /api/admin/overview`
- `POST /api/admin/restaurants/{id}/availability` with `open=true|false`
- `POST /api/admin/orders/{id}/status` with `status=CONFIRMED|PREPARING|OUT_FOR_DELIVERY|DELIVERED|CANCELLED`

New account registrations are stored in MySQL and survive API restarts. The legacy OTP/session flow, rider demo state, marketplace catalog, customer sessions, and demo orders still use the existing demo storage and are not backed by the new account table. Orders created by a customer create an offer in the rider portal; rider pickup and completion updates flow back into customer tracking. The demo API seeds sample third-party offers and returns them only while the rider is online.

## Integration boundary

The Swiggy- and Zomato-labelled jobs are **sample data**. This prototype does not connect to any platform or access real partner accounts. The new registration endpoint persists profiles and returns `PENDING_VERIFICATION`, but it does not send an SMS, verify a phone number, or establish a login session. The legacy OTP codes are shown on screen and legacy accounts/sessions exist only in Java server memory. Admin APIs are intentionally unauthenticated demo endpoints. The API binds to loopback by default; do not expose these endpoints publicly or use them in production without adding authentication and authorization. Use fictional test details only.

The identity screen is also a preview: it does not collect Aadhaar numbers, document images, or selfie/face data and does not perform KYC. Production onboarding requires an authorized identity/liveness provider, explicit consent, secure data handling, and legal review. Do not collect or store raw Aadhaar or biometric data in this demo. Real SMS OTP, persistent accounts, role-based admin authorization, a production database, real payment provider, live order ingestion, location, notifications, payout settlement, and platform-specific status callbacks require production services and approved integrations.

### Getting production partner access

Rider Foods is configured for a local demo, not connected to Swiggy, Zepto, or Blinkit. A rider app cannot retrieve another platform's dispatch feed merely by using its consumer app. Choose the business relationship first:

- If Rider Foods operates a fleet, contact each platform through its official fleet/enterprise partner channel and request written approval for rider dispatch/order APIs, event schemas, test credentials, and production terms.
- If riders join each platform individually, they must onboard through that platform's own rider program. Do not copy rider-app credentials or automate access to consumer/rider apps.
- Swiggy publishes an enterprise application route for its commerce APIs. That is an application and approval process; confirm directly with Swiggy that the approved scope covers the specific rider-dispatch use case.
- Blinkit's public Fleet Portal is a fleet/logistics onboarding channel. Request an explicit technical agreement for any order events; fleet onboarding alone is not API authorization.
- Zepto's public partner portal is for brand/seller onboarding. Contact Zepto for any separate fleet or order-dispatch integration; seller access is not rider-feed access.

Only implement provider adapters after receiving the platform's approved API/webhook specification. Keep each adapter separate, authenticate exactly as specified by that provider, verify webhook signatures, reject duplicates with idempotency keys, and map provider statuses into the shared order lifecycle. Never scrape private endpoints or store a platform rider's password.

### Aadhaar and selfie verification

The demo onboarding button is not verification. Before enabling real identity checks, select a provider and get legal/compliance approval for Rider Foods' role and purpose. UIDAI's offline-verification program requires the appropriate OVSE registration and informed holder consent; UIDAI's FAQ says offline verification cannot be performed on behalf of another entity. Confirm the exact model with UIDAI and counsel before implementing it. Use a provider-hosted or SDK verification flow, and retain only the minimum permitted verification result/reference and audit metadata—not raw Aadhaar numbers or selfie/face images in this app. Store provider secrets only in a server-side secrets manager, never in React or source control.

Official starting points: [Swiggy Developers](https://developers.swiggy.com/), [Swiggy Builders Club enterprise access](https://mcp.swiggy.com/builders/enterprises/), [Blinkit Fleet Portal](https://fleet.blinkit.com/), [Zepto brand partners](https://brands.zepto.co.in/), [UIDAI OVSE information](https://uidai.gov.in/mr/ovse), and [UIDAI OVSE FAQ](https://uidai.gov.in/en/ovse-faq).
