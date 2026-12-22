# Rider-Foods
# Rider Foods

Rider Foods is a rider-partner application. The responsive React web app opens directly into rider registration, sign-in, and delivery tools; it does not show customer/admin app choices. The Java API uses Spring Boot with MySQL persistence.

Rider accounts can register and log in using a mobile number and password. Passwords are BCrypt-hashed, account sessions are stored in the database, and the browser receives an HttpOnly session cookie. Riders can submit a consented selfie and one Aadhaar/PAN front photo for encrypted manual review by a configured admin. Pending riders cannot access delivery actions until review approval.

The rider onboarding status page and dashboard include an opt-in browser GPS map using OpenStreetMap tiles. Coordinates are kept in the current browser session and are not sent to Rider Foods yet. New orders placed through the Rider Foods customer app can enter the rider offer feed and trigger an in-app popup while online; official Swiggy/Zomato/Zepto/Blinkit feeds are not connected.

## Run locally

Requirements: Node.js 20+, JDK 21+, and Maven 3.9+. Docker Desktop with Docker Compose is needed for the MySQL setup.

1. Choose a database:

   For MySQL, start the local database from the project root:

   ```powershell
   Copy-Item .env.example .env
   # Edit .env and replace both sample passwords.
   docker compose up -d mysql
   ```

   The database port is published only on `127.0.0.1`. The named Docker volume keeps local database data between restarts.

   If Docker is not installed, the persistent local H2 profile can run the web signup/login flow:

   ```powershell
   cd backend
   mvn spring-boot:run -Dspring-boot.run.profiles=local
   ```

   The local profile stores its database under `backend\data\` and is for development only.

   With the local profile active, registering or signing in as a rider opens the rider dashboard in local-preview mode. Existing riders can also choose **Use local preview OTP instead** at login. The API returns the fixed development code `246810` directly to the local UI; it is not sent by SMS, expires after five minutes, and allows at most five attempts. Preview access does not verify the rider's phone or identity or change either account status. The local registration preview and OTP endpoint are unavailable outside the `local` profile.

   To enable manual review, set these backend environment variables before starting Spring Boot:

   - `APP_MANUAL_REVIEW_USERNAME` and `APP_MANUAL_REVIEW_PASSWORD`: a strong, private admin credential pair.
   - `APP_MANUAL_REVIEW_ENCRYPTION_KEY`: Base64 encoding of a randomly generated 32-byte key. Keep it in a secrets manager or private environment configuration; losing it makes pending photos unreadable. Never commit it.

   Generate the key in PowerShell with:

   ```powershell
   $keyBytes = New-Object byte[] 32
   $random = [Security.Cryptography.RandomNumberGenerator]::Create()
   $random.GetBytes($keyBytes)
   $env:APP_MANUAL_REVIEW_ENCRYPTION_KEY = [Convert]::ToBase64String($keyBytes)
   $random.Dispose()
   ```

   The password must be at least 16 characters. The workflow is disabled when these values are missing. Admins sign in at `http://localhost:5173/admin/manual-review`. Do not reuse rider passwords for this account.

2. To run with MySQL, start the Spring Boot API in another terminal:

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

   Flyway applies the database schema migrations on startup. The API binds to `127.0.0.1:8080` by default.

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

The React/Vite frontend is focused on the rider partner:

- `/home`, `/deliveries`, `/earnings`, `/profile`: rider partner portal
- `/login`, `/register`: rider account creation and password login
- Pending riders see the consent-based manual-review form and remain blocked from delivery actions until a configured admin approves them; the local profile still permits explicitly marked preview access without changing verification status

The Expo app lives in `mobile\` and supports native account registration, password sign-in, and sign-out.

The Spring Boot API and compatibility routes live under `backend\src\main\java\com\riderfoods`:

- `api`: Spring configuration, API errors, and a servlet bridge to the existing demo router
- `auth`: persisted registration, password verification, and database-backed session cookies
- `rider`: rider profile, database-backed availability, and delivery dispatch
- `jobs`: persistent delivery offers, per-rider declines, assignment, and status transitions
- `marketplace`: customer demo OTP sessions, restaurant catalog, orders, and admin preview endpoints

## API

- `GET /api/health`
- `POST /api/auth/register` with JSON `{ "name": "Asha Kumar", "phone": "9876543210", "password": "a-long-password", "role": "RIDER" }`; accepts `RIDER` or `CUSTOMER`, stores a BCrypt password hash, creates a database session, and returns a `PENDING_VERIFICATION` account
- `POST /api/auth/login` with JSON `{ "phone": "9876543210", "password": "a-long-password", "role": "RIDER" }`; returns the same generic error for unknown accounts and incorrect passwords
- Local profile only: `POST /api/auth/local-otp/request-code` and `POST /api/auth/local-otp/login` provide a fixed, in-process development code for existing rider accounts; this is not phone verification
- `GET /api/auth/session` returns the current account from the HttpOnly session cookie
- `POST /api/auth/logout` revokes the database session and clears its cookie
- `GET /api/rider/profile`
- `GET /api/rider/jobs?filter=available|active|completed`
- `POST /api/rider/availability` with `online=true|false`
- `POST /api/rider/jobs/{id}/accept`
- `POST /api/rider/jobs/{id}/decline`
- `POST /api/rider/jobs/{id}/status` with `status=PICKED_UP|DELIVERED`
- Local profile only: `GET /api/customer/auth/session`
- Local profile only: `POST /api/customer/auth/request-code` with `intent=register|login`, `phone`, and `name` for registration; returns a visible demo code
- Local profile only: `POST /api/customer/auth/verify-code` with `intent`, `phone`, and `code`; establishes an HttpOnly, SameSite customer session cookie
- Local profile only: `POST /api/customer/auth/logout`
- `GET /api/customer/restaurants`
- `GET /api/customer/orders` (customer session required)
- `POST /api/customer/orders` with `restaurantId`, `items` (`menu-item-id:quantity` comma-separated), and `address`
- Local preview opt-in only (`APP_ADMIN_PREVIEW_ENABLED=true`): `GET /api/admin/overview`
- Local preview opt-in only: `POST /api/admin/restaurants/{id}/availability` with `open=true|false`
- Local preview opt-in only: `POST /api/admin/orders/{id}/status` with `status=CONFIRMED|PREPARING|OUT_FOR_DELIVERY|DELIVERED|CANCELLED`
- With a rider session and encryption configured: `GET /api/rider/verification` and multipart `POST /api/rider/verification` (`documentType=AADHAAR|PAN`, `consent=true`, `selfie`, and `document`)
- With configured admin credentials: `POST /api/admin/manual-review/login`, `GET /api/admin/manual-review/submissions`, admin-only image reads and decision endpoints under `/api/admin/manual-review/submissions/{id}`, plus `POST /api/admin/manual-review/logout`

Rider accounts, password sessions, availability, delivery offers, assignments, order summaries, and restaurant open/closed overrides are stored in MySQL (or in the persistent local H2 development profile). Rider availability is forced offline at API startup so a crashed or restarted process cannot leave riders accepting offers. Offers are shared between online riders, a database lock prevents two riders accepting the same offer, and a decline hides the offer only for that rider. Rider pickup and delivery updates are saved with the order and reflected in customer tracking. The rider feed does not seed fake third-party offers.

The local profile is a preview, not a production deployment: its customer accounts, OTP challenges, and customer login sessions are still in memory; restaurant/menu content and several admin dashboard metrics are sample data. Customer preview routes are enabled only by the local profile. The unauthenticated admin preview is disabled by default even locally; opt into it only on a trusted development machine by setting `APP_ADMIN_PREVIEW_ENABLED=true`. Local preview OTP does not verify a rider. Configure a real admin authorization strategy and a real customer phone-verification provider before enabling those flows outside a trusted local machine.

## Integration boundary

This app does not connect to Swiggy, Zomato, Zepto, or Blinkit or access their partner accounts. Rider Foods customer orders are the only orders dispatched by the current in-app flow. Password login is implemented, but the app does not send SMS or independently verify phone ownership. A rider-submitted photo is reviewed manually by an admin; it is not checked with UIDAI/PAN services. The local-only preview OTP does not verify an account; do not treat a pending account as approved. Customer OTP codes and sessions remain an in-memory local preview. The older marketplace admin preview endpoints remain unauthenticated when local preview is enabled and are separate from the credential-protected manual-review admin. The API binds to loopback by default; do not expose these endpoints publicly or use real identity documents without HTTPS, privacy/legal approval, backup/retention controls, strong admin credentials, and production access controls. Use fictional test details unless those safeguards are in place.

The manual-review option is an initial workflow without paid verification APIs—not official UIDAI/PAN verification, eKYC, liveness detection, or proof that a document is authentic. Riders explicitly consent and choose when to open the camera or select JPEG/PNG photos; the app does not auto-capture. Photos are encrypted with AES-GCM before database storage, viewable only by the separately configured admin session, and removed from the active submission when an admin decides. Database backups may retain encrypted copies, so configure backup access and retention appropriately. The app does not extract document numbers or perform face matching. Approval requires the reviewer to attest that they manually reviewed the photos and contacted the rider. Obtain legal/privacy approval for the intended manual process before using real identity documents; configure retention, secure backups, HTTPS, admin rate limiting, and operational access controls before production. Set `VITE_SUPPORT_EMAIL` in the frontend environment to enable the support email action. The map uses browser geolocation only after the rider taps the location button; coordinates are not sent to the backend. Before production, configure an approved map tile provider (the current no-key option uses OpenStreetMap tiles) and implement secure, consent-based location updates. SMS verification, third-party order ingestion, location tracking, notifications, payout settlement, and platform-specific status callbacks require production services and approved integrations.

### Getting production partner access

Rider Foods is configured for a local demo, not connected to Swiggy, Zepto, or Blinkit. A rider app cannot retrieve another platform's dispatch feed merely by using its consumer app. Choose the business relationship first:

- If Rider Foods operates a fleet, contact each platform through its official fleet/enterprise partner channel and request written approval for rider dispatch/order APIs, event schemas, test credentials, and production terms.
- If riders join each platform individually, they must onboard through that platform's own rider program. Do not copy rider-app credentials or automate access to consumer/rider apps.
- Swiggy publishes an enterprise application route for its commerce APIs. That is an application and approval process; confirm directly with Swiggy that the approved scope covers the specific rider-dispatch use case.
- Blinkit's public Fleet Portal is a fleet/logistics onboarding channel. Request an explicit technical agreement for any order events; fleet onboarding alone is not API authorization.
- Zepto's public partner portal is for brand/seller onboarding. Contact Zepto for any separate fleet or order-dispatch integration; seller access is not rider-feed access.

Only implement provider adapters after receiving the platform's approved API/webhook specification. Keep each adapter separate, authenticate exactly as specified by that provider, verify webhook signatures, reject duplicates with idempotency keys, and map provider statuses into the shared order lifecycle. Never scrape private endpoints or store a platform rider's password.

### Aadhaar and selfie verification

Manual review is an internal onboarding decision and must not be presented as official Aadhaar/PAN verification. For automated production checks, select an authorized provider and obtain legal/compliance approval for Rider Foods' role and purpose. UIDAI's offline-verification program requires the appropriate OVSE registration and informed holder consent; UIDAI's FAQ says offline verification cannot be performed on behalf of another entity. For provider integrations, retain only the minimum permitted verification result/reference and audit metadata, and keep provider secrets server-side.

Official starting points: [Swiggy Developers](https://developers.swiggy.com/), [Swiggy Builders Club enterprise access](https://mcp.swiggy.com/builders/enterprises/), [Blinkit Fleet Portal](https://fleet.blinkit.com/), [Zepto brand partners](https://brands.zepto.co.in/), [UIDAI OVSE information](https://uidai.gov.in/mr/ovse), and [UIDAI OVSE FAQ](https://uidai.gov.in/en/ovse-faq).
