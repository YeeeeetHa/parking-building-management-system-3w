# License Plate OCR

## Mục tiêu

OCR biển số là lớp đối chiếu phụ cho nhân viên khi quét QR check-in/check-out. QR vẫn là luồng chính. Nếu OCR không khả dụng, không đọc được biển số, hoặc đọc sai, hệ thống chỉ hiển thị cảnh báo để nhân viên kiểm tra.

## Cấu hình

Trên máy chạy Tomcat, đặt biến môi trường:

```powershell
$env:OCR_API_KEY="your_plate_recognizer_token"
```

Tùy chọn:

```powershell
$env:OCR_API_URL="https://api.platerecognizer.com/v1/plate-reader/"
$env:OCR_REGIONS="vn"
```

Sau khi đổi biến môi trường, restart Tomcat để servlet đọc được giá trị mới.

## Database

Chạy migration:

```sql
database/outdated/2026-08-07_license_plate_ocr.sql
```

Log OCR được lưu ở bảng `License_plate_ocr_log`, gồm ảnh, biển số chuẩn, biển số OCR, confidence, kết quả so khớp, loại sự kiện `CHECK_IN`/`CHECK_OUT`, staff và thời gian.

## API

`POST /api/v1/ocr/license-plate`

Quyền: `manager`, `staff`, `parking_staff`, `attendant` theo quyền vận hành cổng hiện tại. `admin` không dùng QR/OCR check-in/check-out.

Multipart form-data:

- `image`: file ảnh xe hoặc biển số
- `ticketId`: optional
- `action`: optional, `CHECK_IN` hoặc `CHECK_OUT`
- `expectedPlate`: optional, nếu không gửi thì backend lấy từ `Ticket/Booking` theo `ticketId`

Kết quả chính:

- `MATCH`: Khớp biển số
- `MISMATCH`: Không khớp biển số
- `UNREADABLE`: Không đọc được biển số
- `OCR_UNAVAILABLE`: chưa cấu hình key hoặc OCR provider lỗi
- `NOT_COMPARED`: OCR đọc được nhưng chưa có biển số chuẩn để so

## Test bằng Postman

1. Chọn method `POST`.
2. URL: `http://localhost:8080/Parking_Slot/api/v1/ocr/license-plate`
3. Tab Authorization: dùng Bearer token của manager/staff/attendant.
4. Tab Body chọn `form-data`.
5. Thêm key `image`, đổi type sang File, chọn ảnh xe.
6. Thêm `ticketId`, ví dụ `1`.
7. Thêm `action`, ví dụ `CHECK_IN`.
8. Bấm Send.

Nếu chưa cấu hình `OCR_API_KEY`, response vẫn HTTP 200 và trả `OCR_UNAVAILABLE`.

Plate Recognizer Snapshot dùng multipart upload field `upload` và trả `results[].plate`, `results[].score`; service hiện tại bọc provider này để sau này có thể đổi OCR khác mà không đổi controller/frontend.
