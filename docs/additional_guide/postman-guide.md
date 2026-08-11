SmartParking — Extended Postman Guide

Purpose
- Document how to import and run the provided Postman collection (docs/SmartParking.postman_collection.json).
- Explain authentication, environment setup, representative requests, and debugging tips.

Prerequisites
- Backend (Tomcat) running on http://localhost:8080 and deployed context /Parking_Slot (default). If Tomcat uses a different port or context, update Postman baseUrl variable.
- Optional: Frontend Vite dev server (SmartParking) running on 5173 when testing browser flows — not required for API tests.

Importing the collection
1. In Postman: File → Import → Choose Files → select repo/docs/SmartParking.postman_collection.json.
2. The collection contains two collection-level variables: baseUrl (default http://localhost:8080/Parking_Slot) and authToken (empty).
3. Create an Environment (e.g., "Local") with baseUrl and authToken if you prefer environment-level control. The collection scripts use collection variables by default.

Authentication
- Login endpoint: POST {{baseUrl}}/api/v1/auth/login with form data: name, password.
- Successful response contains access_token and may set a cookie SP_AUTH.
- The collection test script auto-saves the access_token into a collection variable named authToken. Postman will then send Authorization: Bearer {{authToken}} for requests using the collection's bearer auth.
- Alternative auth flows: Google Login (POST /api/v1/auth/google), cookie-based auth (SP_AUTH) — you may paste cookie into Postman cookie jar.

Recommended test sequence (sanity check)
1. POST Login — use admin/123456 (or another known account) to obtain token.
2. GET My Profile — confirm token is accepted.
3. GET Slot Map — public endpoint; confirm available slots.
4. POST Create Booking — test payment create path (Cash returns immediate ticket JSON).
5. POST Check-In / POST Check-Out (staff endpoints) — require staff token.

Representative requests (copy into Postman if needed)
- POST Login
  - URL: {{baseUrl}}/api/v1/auth/login
  - Content-Type: application/x-www-form-urlencoded
  - Body: name=admin, password=123456

- GET Slot Map (public)
  - URL: {{baseUrl}}/api/v1/payment/slots?arrivalTime=2026-07-22T08:00:00&departureTime=2026-07-22T18:00:00

- POST Create Booking (cash)
  - URL: {{baseUrl}}/api/v1/payment/create
  - Body (form): customerName, customerPhone, licensePlate, vehicleType, slotId, targetTime, departureTime, paymentMethod=Cash

Curl examples
- Login (curl form):
  curl -X POST "{{baseUrl}}/api/v1/auth/login" -d "name=admin&password=123456"

- Get slot map:
  curl "{{baseUrl}}/api/v1/payment/slots?arrivalTime=2026-07-22T08:00:00&departureTime=2026-07-22T18:00:00"

Notes about cookie vs bearer auth
- The backend supports both token bearer and cookie (SP_AUTH). For Postman automated tests prefer bearer token in Authorization header.
- If you manually authenticate in browser and want to reuse that session in Postman, use Postman Cookie Manager to import the SP_AUTH cookie for the baseUrl domain.

Testing VNPay mock flow (dev)
- Use POST /api/v1/payment/create with paymentMethod=VNPay to get txnRef and paymentUrl.
- For local testing, the collection includes POST /api/v1/payment/confirm to simulate VNPay callback — use this to mark payment as confirmed and receive ticket JSON.

Troubleshooting
- 401 responses: confirm Authorization header contains Bearer {{authToken}} and authToken is set (collection or environment). Re-run Login and ensure test script set the variable.
- CORS errors when calling API from browser: when running Vite dev server, use the provided vite.config.ts proxy which forwards /Parking_Slot to backend; otherwise configure CORS on backend for development.
- 404 responses: verify baseUrl variable prefix includes /Parking_Slot if running the app under that context. The repo's frontend assumes the context path.
- Slow or blocked network: ensure Tomcat is listening on expected port and not restricted by firewall.

Advanced: creating scoped Postman Environment
- Create environment variables: baseUrl, authToken, resetToken, sampleBookingId.
- Use test scripts to set and persist values from server responses (collection already sets authToken on login).

Where to find endpoints in code
- Backend servlets: src\\java\\controller — look for @WebServlet mappings or controller URL patterns.
- Frontend API wrappers: SmartParking/src/pages/admin/adminApi.ts and SmartParking/src/pages/admin/adminShared.ts — helpful for expected request shapes.

What the supplied collection covers
- Auth flows (login/google/forgot/reset)
- Staff booking operations (checkin/checkout/approve/relocate/edit/cancel/remove)
- Payment and booking creation, hold/release/renew, AI slot suggestion, mock payment confirm
- Profile and staff management, incidents, and admin endpoints
