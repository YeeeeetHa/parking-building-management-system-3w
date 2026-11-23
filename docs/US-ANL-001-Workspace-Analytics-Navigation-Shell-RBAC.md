### 5.1. Workspace Analytics

#### 5.1.1. US-ANL-001 – Điều hướng không gian làm việc Phân tích, Khung giao diện (Shell) và Kiểm soát truy cập theo vai trò (RBAC) (Phạm Tùng Dương)

#### 5.1.1.1. Mục tiêu

Cung cấp khung giao diện làm việc thống nhất (Workspace Shell — `AdminLayout`), cơ chế điều hướng theo vai trò và kiểm soát truy cập phân quyền (RBAC) hai lớp (Frontend Route Guard + Backend API Filter/Controller) cho phân hệ **Workspace Analytics** (gồm trang tổng quan hệ thống `/admin/dashboard` và trang báo cáo phân tích `/admin/reports`). Chức năng đảm bảo người dùng có thẩm quyền (**Manager**) truy cập, chuyển đổi liền mạch giữa các màn hình phân tích, duy trì/làm mới phiên đăng nhập an toàn, đồng thời ngăn chặn người dùng chưa xác thực hoặc không đủ quyền truy cập vào giao diện và dữ liệu phân tích.

#### 5.1.1.2. Tác nhân

- **Tác nhân chính:**
  - **Parking Facility Manager (`manager`):** Vai trò duy nhất được cấp quyền truy cập và điều hướng đầy đủ trong không gian làm việc Workspace Analytics trên giao diện Frontend (`/admin/dashboard`, `/admin/reports`) và khai thác các API phân tích.
- **Tác nhân liên quan:**
  - **System Administrator (`admin`):** Được xác thực trong cùng khung giao diện `AdminLayout` nhưng không thấy các mục điều hướng Analytics trên thanh bên và bị chặn truy cập route Frontend (`/admin/dashboard`, `/admin/reports` chuyển hướng sang `/access-denied`); ở tầng Backend vẫn được phân quyền gọi các API phân tích để phục vụ quản trị/kiểm thử kỹ thuật.
  - **Parking Staff (`staff`) & Parking Attendant (`attendant`):** Sử dụng thanh điều hướng nghiệp vụ riêng (`staffNavItems`), bị chặn truy cập route `/admin/dashboard` và `/admin/reports` ở tầng Frontend, và bị từ chối với mã `403 Forbidden` khi gọi các API báo cáo (`/api/v1/reports`, `/api/v1/reports/filters`) ở tầng Backend.
  - **Khách chưa đăng nhập / Khách hàng (`customer`):** Không có Staff Token (`SP_AUTH`), bị chuyển hướng về `/login` trên Frontend và bị từ chối với mã `401 Unauthorized` tại `ApiAuthFilter` ở Backend.
  - **Hệ thống (Frontend SPA & Backend API):** Thực hiện kiểm tra phiên, kiểm tra quyền truy cập, nạp danh mục bộ lọc phân tích, làm mới token ngầm và ghi nhận nhật ký đăng xuất.

#### 5.1.1.3. Điều kiện trước

- Hệ thống Backend (Java Servlet/JPA) và cơ sở dữ liệu SQL Server đang hoạt động bình thường; `ApiAuthFilter` đã được kích hoạt cho toàn bộ đường dẫn `/api/v1/*`.
- Người dùng thuộc nhóm nhân sự nội bộ (đặc biệt là tài khoản có vai trò `manager`) đã tồn tại ở trạng thái hoạt động (`ACTIVE`) trong bảng `Staff`.
- Để thực hiện luồng chính thành công: Người dùng đã đăng nhập thành công với vai trò `manager`, trình duyệt đang lưu thông tin phiên hợp lệ (`sp_session`, `sp_user_role`, `sp_user_login_time`, `access_token` và/hoặc cookie `SP_AUTH` còn hiệu lực trong thời hạn phiên).

#### 5.1.1.4. Điều kiện sau

- **Trường hợp thành công:**
  - Người dùng `manager` được hiển thị đầy đủ khung giao diện `AdminLayout` (thanh bên điều hướng có thể thu gọn/mở rộng, thanh tiêu đề chứa chuông thông báo `NotificationBell` và menu tài khoản, vùng nội dung chuyển trang mượt mà).
  - Các màn hình phân tích (`/admin/dashboard` – *System Overview* và `/admin/reports` – *Reports & Analytics*) tải thành công dữ liệu từ các API tương ứng; thời hạn phiên trên Backend được gia hạn trượt (*sliding expiration*) qua `SessionManager.touchToken()`.
  - Trạng thái thu gọn/mở rộng thanh bên được lưu bền vững vào `localStorage` (`sp_sidebar_collapsed`).
  - Khi người dùng đăng xuất từ menu tài khoản, token phiên bị thu hồi ở Backend, cookie `SP_AUTH` bị xóa (`Max-Age=0`), nhật ký `LOGOUT` được ghi vào `Audit_log`, dữ liệu phiên trình duyệt bị xóa sạch và trình duyệt chuyển về `/login`.
- **Trường hợp bị từ chối hoặc hết phiên:**
  - Không có dữ liệu phân tích nào bị rò rỉ; người dùng chưa đăng nhập bị chuyển hướng về `/login` (kèm tham số `redirect`), người dùng sai vai trò bị chuyển hướng về `/access-denied` (Frontend) hoặc nhận phản hồi JSON `403 Forbidden` (Backend).

#### 5.1.1.5. Kích hoạt

- Người dùng có vai trò `manager` hoàn tất đăng nhập (hệ thống tự động chuyển hướng tới `/admin/dashboard`), **hoặc**
- Người dùng đang ở trong khung quản trị chọn mục **System Overview** (`/admin/dashboard`), **Reports** (`/admin/reports`) trên thanh điều hướng bên trái (sidebar), nhấp các thẻ liên kết điều hướng nhanh từ Dashboard, **hoặc**
- Người dùng nhập trực tiếp URL `/admin/dashboard` hoặc `/admin/reports` trên thanh địa chỉ trình duyệt, hoặc tương tác với các điều khiển của Workspace Shell (thu gọn/mở rộng sidebar, mở menu tài khoản, đăng xuất).

#### 5.1.1.6. Luồng sự kiện chính

| Bước | Tác nhân | Hành động / Phản hồi |
| --- | --- | --- |
| 1 | Manager | Đăng nhập thành công hoặc truy cập đường dẫn `/admin/dashboard` (hoặc chọn **System Overview** / **Reports** trên thanh điều hướng). |
| 2 | Hệ thống (Frontend) | Component `ProtectedRoute` gọi hook `useAuth()` để kiểm tra thời gian sống của phiên phía client (tối đa 24 giờ qua `sp_user_login_time`), sự tồn tại của token (`SP_AUTH` / `access_token` / `sp_session`) và đối chiếu vai trò người dùng với danh sách `allowedRoles` (`['manager']`). |
| 3 | Hệ thống (Frontend) | Khởi tạo khung giao diện `AdminLayout` (Workspace Shell): đọc trạng thái thu gọn sidebar (`sp_sidebar_collapsed`), lọc danh sách mục điều hướng `navItems` theo vai trò `manager` (hiển thị **System Overview**, **Reports** và các phân hệ nghiệp vụ được cấp quyền), hiển thị `NotificationBell` và nút menu tài khoản ở góc trên bên phải. |
| 4 | Hệ thống (Frontend → Backend) | Khi `AdminLayout` được mount lần đầu, thực hiện kiểm tra phiên chủ động bằng cách gọi `GET /api/v1/dashboard/staff` kèm header `Authorization: Bearer <token>` và cookie cùng nguồn (`credentials: 'same-origin'`). |
| 5 | Hệ thống (Backend) | `ApiAuthFilter` chặn yêu cầu, trích xuất token theo thứ tự ưu tiên (`Bearer` header → cookie `SP_AUTH` → query param `token`), xác thực token trong `SessionManager` và gia hạn trượt (`touchToken`). Sau đó `StaffDashboardController` kiểm tra vai trò qua `AuthUtils.requireRole(...)` và trả về HTTP `200 OK` cùng dữ liệu tổng quan. |
| 6 | Hệ thống (Frontend → Backend) | Trang phân tích đang mở (`/admin/dashboard` hoặc `/admin/reports`) tự động tải cấu hình bộ lọc từ `GET /api/v1/reports/filters` và dữ liệu nghiệp vụ từ `GET /api/v1/dashboard/staff` (cho System Overview) hoặc `GET /api/v1/reports` (cho Reports & Analytics). |
| 7 | Hệ thống (Backend) | `AnalyticsFilterController` và `ReportController` kiểm tra phân quyền vai trò (`admin`, `manager`), truy vấn dữ liệu chỉ đọc thông qua `AnalyticsJpaController` và trả về JSON với mã HTTP `200 OK`. |
| 8 | Hệ thống (Frontend) | Cập nhật tiêu đề tab trình duyệt (`PageTitle`: *System Overview* hoặc *Reports & Analytics*) và hiển thị giao diện phân tích trong vùng nội dung chính kèm hiệu ứng chuyển trang (`AnimatePresence` / `motion.div`). |
| 9 | Manager | Chuyển đổi qua lại giữa **System Overview** và **Reports** trên thanh bên, nhấn nút thu gọn/mở rộng sidebar (lưu vào `sp_sidebar_collapsed`), hoặc nhấn vào các thẻ KPI liên kết nhanh (như thẻ *Total revenue* dẫn tới `/admin/reports`). |
| 10 | Manager | (Tùy chọn) Mở menu tài khoản trên thanh tiêu đề để xem tên, vai trò hiện tại và chọn **Log out**. |
| 11 | Hệ thống | Gửi `POST /api/v1/auth/staff/logout` để thu hồi token, xóa cookie `SP_AUTH`, ghi nhật ký `LOGOUT` vào bảng `Audit_log`; đồng thời xóa `sessionStorage` và `localStorage` ở Frontend rồi chuyển hướng người dùng về `/login`. |

#### 5.1.1.7. Luồng thay thế và ngoại lệ

**5.1.1.7.1. Truy cập khi chưa đăng nhập hoặc phiên phía client đã quá hạn 24 giờ**

- **Tình huống:** Người dùng chưa đăng nhập, đã xóa phiên, hoặc thời gian từ `sp_user_login_time` vượt quá `86.400.000 ms` (24 giờ) cố gắng truy cập `/admin/dashboard` hoặc `/admin/reports`.
- **Xử lý của hệ thống:** `useAuth()` tự động gọi `clearAuth()` (nếu quá hạn) và trả về `isAuthenticated = false`. `ProtectedRoute` chặn render giao diện và chuyển hướng ngay sang `/login` (kèm trạng thái đường dẫn cũ). Nếu `AdminLayout` phát hiện không có token, hệ thống chuyển hướng sang `/login?redirect=<encoded_path>`.

**5.1.1.7.2. Truy cập sai vai trò trên giao diện Frontend (`admin`, `staff`, `attendant`)**

- **Tình huống:** Người dùng đã đăng nhập với vai trò `admin`, `staff` hoặc `attendant` nhập trực tiếp URL `/admin/dashboard` hoặc `/admin/reports` trên thanh địa chỉ.
- **Xử lý của hệ thống:** `ProtectedRoute` kiểm tra vai trò hiện tại không nằm trong `allowedRoles={['manager']}` và tự động chuyển hướng trình duyệt sang trang `/access-denied` (`AccessDeniedPage`), hiển thị thông báo *"You Don't Have Access"* cùng hai nút thao tác **Return to Home** và **Go Back**. Trên thanh điều hướng sidebar của các vai trò này, hai mục **System Overview** và **Reports** cũng hoàn toàn không được hiển thị.

**5.1.1.7.3. Gọi trực tiếp API phân tích không có token hoặc dùng token không hợp lệ / Customer Token**

- **Tình huống:** Client bên ngoài hoặc khách hàng (chỉ có cookie `SP_CUST_AUTH`) gọi trực tiếp `GET /api/v1/dashboard/staff`, `GET /api/v1/reports` hoặc `GET /api/v1/reports/filters`.
- **Xử lý của hệ thống:** `ApiAuthFilter` áp dụng cơ chế *fail-closed* cho mọi endpoint nhân sự `/api/v1/*`, từ chối ngay yêu cầu trước khi tới servlet và trả về mã HTTP `401 Unauthorized` với nội dung JSON `{"success":false,"message":"Unauthorized"}`.

**5.1.1.7.4. Gọi trực tiếp API báo cáo/bộ lọc bằng vai trò không đủ quyền (`staff`, `attendant`)**

- **Tình huống:** Tài khoản `staff` hoặc `attendant` có token hợp lệ nhưng gọi trực tiếp `GET /api/v1/reports` hoặc `GET /api/v1/reports/filters` qua API client.
- **Xử lý của hệ thống:** Yêu cầu vượt qua lớp xác thực `ApiAuthFilter` nhưng bị chặn bởi `AuthUtils.requireRole(request, response, sessions, "admin", "manager")` tại `ReportController` và `AnalyticsFilterController`, trả về mã HTTP `403 Forbidden` với JSON `{"success":false,"error":"FORBIDDEN","message":"You do not have permission to access this resource"}`. Trên Frontend (nếu xảy ra `403` từ API), `requestJson` ném `ApiError` và hiển thị cảnh báo qua component `Alert`.

**5.1.1.7.5. Phiên hết hạn trong quá trình thao tác và cơ chế tự động làm mới token (Silent Token Refresh)**

- **Tình huống:** Khi người dùng đang làm việc trong Workspace Analytics và gửi yêu cầu qua `requestJson`, Backend trả về mã `401 Unauthorized`.
- **Xử lý của hệ thống:**
  1. `adminApi.ts` gộp các yêu cầu `401` đồng thời vào một `refreshPromise` duy nhất để tránh xung đột (*race condition*) và gọi `POST /api/v1/auth/staff/refresh`.
  2. Nếu `TokenRefreshController` xác thực token cũ hợp lệ, hệ thống phát hành `access_token` mới, thu hồi token cũ, cập nhật cookie `SP_AUTH` (`Max-Age=28800`), lưu token mới vào bộ nhớ trình duyệt và tự động gửi lại yêu cầu ban đầu.
  3. Nếu làm mới token thất bại (hoặc session ping trong `AdminLayout` nhận `401`), Frontend gọi `clearAuth()` và chuyển hướng về `/login?redirect=<encoded_path>`.

**5.1.1.7.6. Lỗi mạng hoặc lỗi máy chủ khi tải dữ liệu / bộ lọc**

- **Tình huống:** Mất kết nối mạng hoặc Backend gặp lỗi nội bộ (`500 Internal Server Error`) khi gọi `/api/v1/reports/filters`, `/api/v1/dashboard/staff` hoặc `/api/v1/reports`.
- **Xử lý của hệ thống:** Khung giao diện `AdminLayout` không đăng xuất người dùng khi session ping gặp lỗi mạng; các trang con bắt ngoại lệ và hiển thị thông báo lỗi thân thiện trên banner `Alert` (ví dụ: *"Analytics filters failed to load."*, *"Dashboard data failed to load."*, *"Report generation failed."*).

#### 5.1.1.8. Quy tắc nghiệp vụ và ghi chú

1. **Phân tách bảo mật hai lớp (Defense-in-Depth RBAC):**
   - **Tầng Frontend (`App.tsx`, `ProtectedRoute.tsx`, `useAuth.ts`, `adminShared.tsx`):**
     - Chỉ vai trò `manager` được phép truy cập route `/admin/dashboard` và `/admin/reports`, đồng thời thấy mục **System Overview** và **Reports** trên thanh bên điều hướng.
     - Màn hình mặc định sau đăng nhập theo vai trò (`LoginPage.tsx` & `PublicOnlyRoute.tsx`): `manager` → `/admin/dashboard`; `admin` → `/admin/facility`; `staff` → `/staff/dashboard`; `attendant` → `/staff/qr-scanner`.
   - **Tầng Backend (`ApiAuthFilter.java`, `AuthUtils.java`, các Controller):**
     - `GET /api/v1/reports` và `GET /api/v1/reports/filters`: Chỉ cho phép `admin`, `manager` (`RPT-02`).
     - `GET /api/v1/dashboard/staff`: Cho phép `admin`, `manager`, `staff`, `attendant` (`RPT-01`) để vừa phục vụ System Overview của Manager, vừa phục vụ kiểm tra phiên của `AdminLayout` và bảng điều khiển theo ca trực `/staff/dashboard` của Staff/Attendant.
2. **Quy tắc cách ly vùng bảo mật API (`ApiAuthFilter`):**
   - Toàn bộ endpoint dưới `/api/v1/*` trừ `/api/v1/auth/*`, `/api/v1/public/*`, `/api/v1/callbacks/*` và `/api/v1/customer/*` đều áp dụng cơ chế *fail-closed* bằng Staff Token (`SP_AUTH`). Cookie/token của khách hàng (`SP_CUST_AUTH`) không thể dùng cho không gian phân tích.
3. **Quy tắc vòng đời phiên (Session Lifecycle):**
   - Token phía Backend có thời hạn sống mặc định 8 giờ (`SESSION_TOKEN_TTL_MILLIS = 28,800,000 ms`, cookie `SP_AUTH` `HttpOnly; SameSite=Lax; Max-Age=28800`) và được gia hạn trượt sau mỗi yêu cầu hợp lệ.
   - Phía Frontend kiểm tra thêm ngưỡng tối đa 24 giờ (`MAX_SESSION_DURATION = 86,400,000 ms`) kể từ thời điểm đăng nhập (`sp_user_login_time`).
4. **Quy tắc tính chỉ đọc (Read-Only Analytics):**
   - Toàn bộ endpoint thuộc Workspace Analytics chỉ cho phép phương thức `GET` và `OPTIONS` (`getAllowedMethods()`), truy vấn chỉ đọc qua `AnalyticsJpaController` và không làm thay đổi trạng thái dữ liệu nghiệp vụ.
5. **Trải nghiệm & khả năng truy cập của Workspace Shell:**
   - Thanh bên hỗ trợ thu gọn/mở rộng có lưu trạng thái (`sp_sidebar_collapsed`), hiển thị `tooltip` (`title`) khi thu gọn, hỗ trợ phím `Escape` và click ngoài vùng để đóng menu tài khoản, và tôn trọng thiết lập `useReducedMotion()` của hệ điều hành khi chuyển trang.

### 5.1.1.9. Minh chứng kiểm thử Backend trên Swagger

Do Use Case `US-ANL-001` bao gồm cơ chế xác thực phiên của Shell, tải cấu hình/dữ liệu Workspace Analytics, kiểm soát phân quyền RBAC (401/403), làm mới phiên và đăng xuất, cần cung cấp minh chứng Swagger cho các API trọng yếu dưới đây.

#### API 1: Kiểm tra phiên Workspace Shell & Tải dữ liệu System Overview (Hợp lệ – Manager)

`[Chèn ảnh chụp Swagger UI cho GET /api/v1/dashboard/staff với vai trò Manager tại đây]`

- **API:** `GET /api/v1/dashboard/staff?startDate=2026-11-23&endDate=2026-11-23`
- **Dữ liệu gửi lên:**
  - **Header:** `Authorization: Bearer <manager_access_token>` (hoặc cookie `SP_AUTH`)
  - **Query params:** `startDate=2026-11-23`, `endDate=2026-11-23`
- **Kết quả mong đợi:** Hệ thống xác thực token hợp lệ qua `ApiAuthFilter`, gia hạn trượt phiên, xác nhận vai trò hợp lệ tại `StaffDashboardController` và trả về HTTP `200 OK` cùng JSON chứa `systemTotals`, `slots`, `revenue`, `sessions`, `operationalSignals`, `activeVehicles`.
- **Kết quả thực tế:** `HTTP 200 OK` — Trả về đầy đủ đối tượng JSON tổng quan hệ thống (ví dụ: `{"startDate":"2026-11-23","endDate":"2026-11-23","systemTotals":{...},"revenue":{...},"slots":{...},"sessions":{...},"activeVehicles":[...]}`).

**Hình 5.1.1-1. Kết quả kiểm thử API `GET /api/v1/dashboard/staff` (200 OK – Manager) trên Swagger**

---

#### API 2: Tải danh mục bộ lọc Workspace Analytics (Hợp lệ – Manager)

`[Chèn ảnh chụp Swagger UI cho GET /api/v1/reports/filters với vai trò Manager tại đây]`

- **API:** `GET /api/v1/reports/filters`
- **Dữ liệu gửi lên:**
  - **Header:** `Authorization: Bearer <manager_access_token>`
- **Kết quả mong đợi:** `AnalyticsFilterController` xác nhận vai trò thuộc `admin` hoặc `manager` và trả về HTTP `200 OK` chứa danh sách tòa nhà (`buildings`), tầng (`floors`), khu vực (`areas`), loại xe (`vehicleTypes`) và nguồn doanh thu (`revenueSources`).
- **Kết quả thực tế:** `HTTP 200 OK` — Trả về JSON danh mục bộ lọc (ví dụ: `{"buildingSupported":true,"buildings":[...],"floors":[...],"areas":[...],"vehicleTypes":[...],"revenueSources":["WALK_IN","STANDARD_BOOKING","MONTHLY_PASS","OVERDUE_FEE","REFUND"]}`).

**Hình 5.1.1-2. Kết quả kiểm thử API `GET /api/v1/reports/filters` (200 OK – Manager) trên Swagger**

---

#### API 3: Tải dữ liệu trang Reports & Analytics (Hợp lệ – Manager)

`[Chèn ảnh chụp Swagger UI cho GET /api/v1/reports với vai trò Manager tại đây]`

- **API:** `GET /api/v1/reports?startDate=2026-11-23&endDate=2026-11-23`
- **Dữ liệu gửi lên:**
  - **Header:** `Authorization: Bearer <manager_access_token>`
  - **Query params:** `startDate=2026-11-23`, `endDate=2026-11-23`
- **Kết quả mong đợi:** `ReportController` xác nhận vai trò hợp lệ (`admin`/`manager`) và trả về HTTP `200 OK` chứa dữ liệu doanh thu, chuỗi thời gian theo ngày/tuần/tháng và lịch sử giao dịch.
- **Kết quả thực tế:** `HTTP 200 OK` — Trả về JSON báo cáo phân tích (ví dụ: `{"startDate":"2026-11-23","endDate":"2026-11-23","revenue":{...},"nonMonthlyPassByDay":[...],"monthlyPassByDay":[...],"transactionHistory":[...]}`).

**Hình 5.1.1-3. Kết quả kiểm thử API `GET /api/v1/reports` (200 OK – Manager) trên Swagger**

---

#### API 4: Kiểm thử RBAC từ chối truy cập – Không có Token (401) & Sai vai trò Staff/Attendant (403)

`[Chèn ảnh chụp Swagger UI cho trường hợp 401 Unauthorized và 403 Forbidden trên GET /api/v1/reports tại đây]`

- **API:** `GET /api/v1/reports` (và `GET /api/v1/reports/filters`)
- **Dữ liệu gửi lên:**
  - *Trường hợp A (Chưa đăng nhập / Token không hợp lệ):* Không gửi header `Authorization` và không có cookie `SP_AUTH`.
  - *Trường hợp B (Không đủ quyền RBAC):* Header `Authorization: Bearer <staff_or_attendant_access_token>`.
- **Kết quả mong đợi:**
  - *Trường hợp A:* `ApiAuthFilter` chặn và trả về HTTP `401 Unauthorized`.
  - *Trường hợp B:* `AuthUtils.requireRole(...)` từ chối và trả về HTTP `403 Forbidden`.
- **Kết quả thực tế:**
  - *Trường hợp A:* `HTTP 401 Unauthorized` — `{"success":false,"message":"Unauthorized"}`
  - *Trường hợp B:* `HTTP 403 Forbidden` — `{"success":false,"error":"FORBIDDEN","message":"You do not have permission to access this resource"}`

**Hình 5.1.1-4. Kết quả kiểm thử RBAC từ chối truy cập (401 Unauthorized & 403 Forbidden) trên Swagger**

---

#### API 5: Làm mới phiên (Silent Refresh) & Đăng xuất khỏi Workspace Shell

`[Chèn ảnh chụp Swagger UI cho POST /api/v1/auth/staff/refresh và POST /api/v1/auth/staff/logout tại đây]`

- **API:** `POST /api/v1/auth/staff/refresh` và `POST /api/v1/auth/staff/logout`
- **Dữ liệu gửi lên:**
  - **Header:** `Authorization: Bearer <manager_access_token>` (body rỗng)
- **Kết quả mong đợi:**
  - `/refresh`: Thu hồi token cũ, cấp phát `access_token` mới cùng cookie `SP_AUTH` mới (`HTTP 200 OK`).
  - `/logout`: Thu hồi token hiện tại, xóa cookie `SP_AUTH` (`Max-Age=0`), ghi nhận `LOGOUT` vào `Audit_log` (`HTTP 200 OK`).
- **Kết quả thực tế:**
  - `/refresh`: `HTTP 200 OK` — `{"success":true,"access_token":"<new_token>","staff_id":"<id>"}`
  - `/logout`: `HTTP 200 OK` — `{"success":true}`

**Hình 5.1.1-5. Kết quả kiểm thử API làm mới phiên và đăng xuất trên Swagger**

### 5.1.1.10. Màn hình Frontend

`[Chèn ảnh chụp toàn màn hình giao diện Workspace Analytics – System Overview (/admin/dashboard) của Manager, thể hiện rõ thanh điều hướng bên trái, nút thu gọn sidebar, chuông thông báo và menu tài khoản tại đây]`

**Hình 5.1.1-6. Giao diện Analytics Workspace Shell – Màn hình System Overview (`/admin/dashboard`) dành cho Manager**

`[Chèn ảnh chụp toàn màn hình giao diện Reports & Analytics (/admin/reports) khi Manager chuyển mục điều hướng từ thanh bên tại đây]`

**Hình 5.1.1-7. Giao diện chuyển hướng sang màn hình Reports & Analytics (`/admin/reports`) trong Workspace Shell**

`[Chèn ảnh chụp toàn màn hình trang từ chối truy cập (/access-denied) khi tài khoản Admin / Staff / Attendant truy cập trực tiếp URL /admin/dashboard hoặc /admin/reports tại đây]`

**Hình 5.1.1-8. Màn hình từ chối truy cập (`/access-denied`) khi tài khoản không đủ quyền truy cập Workspace Analytics**
