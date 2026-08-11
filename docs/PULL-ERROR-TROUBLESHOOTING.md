# Huong dan kiem tra loi sau khi Pull Code

Tai lieu nay dung cho du an Parking Building Management System sau moi lan pull code tu `main`.
Du an backend dung Java EE Servlet/JPA namespace `javax` tren Tomcat 9, build bang Ant. Frontend React + TypeScript nam trong `SmartParking`.

## 1. Quy trinh kiem tra nhanh

Chay cac lenh sau tu thu muc goc repo:

```powershell
git status
git diff --stat
git diff --staged --stat
git log --oneline --decorate -15
git branch --show-current
git remote -v
rg -n "^(<<<<<<<|=======|>>>>>>>)" . -g "!build/**" -g "!dist/**" -g "!node_modules/**" -g "!SmartParking/node_modules/**"
ant clean dist
```

Neu co thay doi React:

```powershell
cd SmartParking
npm.cmd install
npm.cmd run build
```

Luu y tren Windows: neu `npm` bi chan boi PowerShell ExecutionPolicy, dung `npm.cmd`.

Cach xem Tomcat log:

- Khi chay bang NetBeans/Ant, xem output cua target `ant run`.
- Neu Tomcat chay rieng, mo thu muc `logs` trong Tomcat home va doc `catalina.*.log` hoac `localhost.*.log`.
- Khi context failed to start, tim dong `Caused by` cuoi cung truoc khi sua.

## 2. Cau truc du an can biet

- Controller: `src/java/controller/`
- DTO/Entity JPA moi: `src/java/dto/`
- JpaController/DAO moi: `src/java/dao/`
- JpaFactory singleton: `src/java/utils/JpaFactory.java`
- Constants dung chung: `src/java/utils/ParkingConstants.java`
- JPQL/native SQL constants: `src/java/utils/SQLCommands.java`
- Persistence Unit: `src/conf/persistence.xml`
- Servlet config: `web/WEB-INF/web.xml`
- React routes: `SmartParking/src/App.tsx`
- React API client: `SmartParking/src/api/`
- React types: `SmartParking/src/types/`
- React pages: `SmartParking/src/pages/`

Khong dung `dao_old` va `dto_old` cho controller moi. Neu can truy van database, them method trong `dao/*JpaController` va query constant trong `SQLCommands.java`.

## 3. Bang tra cuu loi

| Trieu chung/loi | Nguyen nhan thuong gap | File can kiem tra | Cach sua | Cach kiem tra lai |
|---|---|---|---|---|
| `package javax.xml.bind.annotation does not exist` | Thieu JAXB khi build bang JDK moi | `lib/`, `nbproject/project.properties`, entity trong `src/java/dto` | Them dung dependency JAXB `javax.xml.bind`, khong doi sang `jakarta` | `ant clean dist` |
| `javax` va `jakarta` bi tron | Pull code tu moi truong Tomcat 10/Jakarta | `src/java/controller`, `src/java/dto`, `web.xml`, `pom/build` | Giu `javax` vi Tomcat 9; doi import sai ve `javax` | `rg -n "jakarta\\." src web` va `ant clean dist` |
| `cannot find symbol` | Class, method, constant bi doi ten hoac thieu sau pull | File loi trong compiler output | Doc caller va callee, them lai method/constant dung tang | `ant clean dist` |
| Method hoac constructor khong ton tai | Controller goi API DAO cu, DAO da bi regenerate | `controller/*`, `dao/*JpaController` | Them method public vao DAO hoac doi call ve method hien co | `ant clean dist` |
| Servlet URL mapping bi trung | Vua co `@WebServlet`, vua map cung URL trong `web.xml` | Controller lien quan, `web/WEB-INF/web.xml` | Chi giu mot mapping dung; endpoint khong doi | `ant clean dist`, sau do deploy Tomcat |
| `context failed to start` | Loi deploy tong quat | Tomcat `logs/localhost*.log`, `catalina*.log` | Doc `Caused by` cuoi cung, sua nguyen nhan goc | Deploy lai |
| `ClassNotFoundException` | Thieu jar hoac class khong duoc build vao WAR | `lib/`, `WEB-INF/lib`, `nbproject/project.properties` | Them dependency dung, kiem tra WAR | `ant clean dist` va deploy lai |
| `NoClassDefFoundError` | Compile co class nhung runtime thieu transitive dependency | `WEB-INF/lib`, Tomcat log | Them jar thieu vao lib/project classpath | Deploy lai |
| `PersistenceException` | PU sai, entity mapping sai, DB unreachable | `src/conf/persistence.xml`, `dto`, Tomcat log | Kiem tra PU `Parking_SlotPU`, provider, entity, JDBC | Deploy lai va test API |
| Khong tim thay Persistence Unit | Ten PU trong code khong khop XML | `JpaFactory.java`, `persistence.xml` | Giu `Persistence.createEntityManagerFactory("Parking_SlotPU")` khop XML | Deploy lai |
| SQL Server connection failed | SQL Server chua chay, sai port, sai credential | `persistence.xml`, SQL Server config | Sua tren may local, khong commit password rieng | Test API JPA |
| HTTP 401 | Thieu token/cookie auth | `AuthUtils`, `SessionManager`, frontend `useAuth` | Dang nhap lai, kiem tra header/cookie | Network tab va API response |
| HTTP 403 | Role khong duoc phep | Controller role check, `ProtectedRoute`, filter | Dong bo role frontend/backend | Test bang tung role |
| HTTP 404 | Sai endpoint hoac route | `API-to-Page-Mapping.md`, controller, `App.tsx`, API client | Giu endpoint backend/frontend khop nhau | Goi lai endpoint |
| API tra 500 | Exception trong controller/DAO/database | Tomcat log, controller, DAO | Doc stacktrace, sua nguyen nhan goc | Goi lai API |
| React import error | Sai duong dan hoac sai hoa/thuong | `SmartParking/src` | Sua import dung file thuc te | `npm.cmd run build` |
| TypeScript type error | API response/type khong khop | `SmartParking/src/types`, `SmartParking/src/api`, page dung data | Cap nhat type dung field JSON backend | `npm.cmd run build` |
| `npm run build` that bai | Thieu dependency, TS error, Vite config loi | `package.json`, `tsconfig`, output build | Chay `npm.cmd install`, sua loi TS/import | `npm.cmd run build` |
| Endpoint frontend/backend khong khop | Doi URL mot phia | `docs/API-to-Page-Mapping.md`, `App.tsx`, `src/api`, controller | Dong bo URL va HTTP method | Build frontend va test API |
| Merge conflict con marker | Conflict chua resolve | File co `<<<<<<<`, `=======`, `>>>>>>>` | Resolve tung file, khong chon ours/theirs hang loat | `rg -n "^(<<<<<<<|=======|>>>>>>>)" .` |
| Push bi rejected vi main co code moi | Remote co commit moi | `git status`, `git fetch origin`, `git log` | Pull/rebase an toan, resolve conflict dung | `git status`, `git push origin main` |

## 4. Nhung file can kiem tra theo loai loi

- Loi route/endpoint: controller trong `src/java/controller`, `@WebServlet`, `web/WEB-INF/web.xml`, `SmartParking/src/App.tsx`, `SmartParking/src/api`.
- Loi dang nhap/phan quyen: auth controller, `AuthUtils`, `SessionManager`, filter auth/role, `SmartParking/src/context/AuthContext.tsx`, `SmartParking/src/hooks/useAuth.ts`.
- Loi JPA: `src/java/dto`, `src/java/dao/*JpaController.java`, `src/java/utils/JpaFactory.java`, `src/conf/persistence.xml`.
- Loi database: `src/conf/persistence.xml`, entity mapping trong `dto`, SQL schema/seed trong `database/`.
- Loi React: `SmartParking/src/pages`, `components`, `api`, `types`, `hooks`.
- Loi deploy: `web/WEB-INF/web.xml`, servlet annotation, thu vien trong `lib`/`WEB-INF/lib`, Tomcat log.

## 5. Cac loi thuc te duoc phat hien trong lan nay

### Loi 1: Ant khong doc duoc cau hinh NetBeans trong sandbox

- Thong bao loi: `AccessDeniedException: C:\Users\LENOVO\AppData\Roaming\NetBeans\30\build.properties`
- Nguyen nhan: Ant can doc cau hinh NetBeans/Tomcat/JDK nam ngoai workspace.
- File da sua: khong sua source cho loi nay.
- Noi dung xu ly: chay lai `ant clean dist` ngoai sandbox duoc phep.
- Lenh kiem tra: `ant clean dist`
- Ket qua: Ant vao duoc buoc compile backend.

### Loi 2: PaymentController goi TicketJpaController.TicketView nhung DAO thieu helper

- Thong bao loi: `cannot find symbol import dao.TicketJpaController.TicketView`
- Nguyen nhan: sau pull, `PaymentController` can helper payment-ticket moi, nhung `TicketJpaController` van la ban generated/partial migration.
- File da sua: `src/java/dao/TicketJpaController.java`, `src/java/utils/SQLCommands.java`
- Noi dung sua: them `TicketView`, `createTicketForBooking`, `createTicketForPaidBooking`, `findByTxnRef`, `markPaymentStatusByBooking` va cac query constants tuong ung.
- Lenh kiem tra: `ant clean dist`
- Ket qua: loi nay het.

### Loi 3: SQLCommands thieu constants ma DAO moi dang goi

- Thong bao loi: `cannot find symbol variable PRICING_RULE_LIST`, `SYSTEM_CONFIG_LIST`, `AUDIT_FOR_TARGET`, `REPORT_DAILY_PAID_NATIVE`, ...
- Nguyen nhan: DAO finance/config/report da duoc migrate nhung file query constants khong con du cac constant sau pull.
- File da sua: `src/java/utils/SQLCommands.java`
- Noi dung sua: bo sung constants cho pricing rule, system config, refund exception, audit timeline, payment booking lookup va report native queries.
- Lenh kiem tra: `ant clean dist`
- Ket qua: loi constants het.

### Loi 4: QRScanController ghi Auditlog theo entity cu va lo type dao_old ra controller

- Thong bao loi: `String cannot be converted to Integer`, `int cannot be converted to Staff`, `cannot find symbol setTargetTable`
- Nguyen nhan: `Auditlog` JPA moi dung `Staff staffId` va field `targetType`; controller van persist audit theo kieu cu. Controller cung dang khai bao truc tiep `dao_old.TicketDAO.ScanResult`.
- File da sua: `src/java/controller/QRScanController.java`, `src/java/dao/TicketJpaController.java`
- Noi dung sua: doi sang `auditLogDAO.record(Integer, action, targetType, targetId, detail)` va them `TicketJpaController.ScanResult` wrapper de controller khong tham chieu `dao_old`.
- Lenh kiem tra: `ant clean dist`
- Ket qua: backend build thanh cong.

### Loi 5: Duplicate mapping PaymentController

- Trieu chung tiem an: Tomcat co the bao duplicate servlet mapping khi deploy.
- Nguyen nhan: `PaymentController` co `@WebServlet("/api/v1/payment/*")`, dong thoi `web.xml` cung khai bao servlet/mapping nay.
- File da sua: `web/WEB-INF/web.xml`
- Noi dung sua: xoa mapping trung trong `web.xml`, giu annotation trong controller. Endpoint khong doi.
- Lenh kiem tra: `ant clean dist`
- Ket qua: WAR build thanh cong.

### Loi 6: Tomcat deploy thieu credential local

- Thong bao loi: `Tomcat password has to be passed as tomcat.password property.`
- Nguyen nhan: target `ant run` can credential Tomcat Manager trong cau hinh local.
- File da sua: khong sua, vi day la secret/cau hinh may ca nhan.
- Noi dung xu ly: dung deploy, khong them password vao source.
- Lenh kiem tra: `ant run`
- Ket qua: deploy chua thuc hien duoc.

### Loi 7: Frontend chua co node_modules va PowerShell chan npm.ps1

- Thong bao loi: `npm.ps1 cannot be loaded because running scripts is disabled`
- Nguyen nhan: PowerShell ExecutionPolicy chan npm shim, va `SmartParking/node_modules` chua co.
- File da sua: khong sua source.
- Noi dung xu ly: dung `npm.cmd install`, sau do `npm.cmd run build`.
- Lenh kiem tra: `npm.cmd run build`
- Ket qua: React build thanh cong; Vite canh bao chunk lon hon 500 kB.

### Loi 8: SlotOperationalStateController con dung dto_old.Booking de gui email

- Thong bao loi: khong gay compile fail, nhung vi pham quy tac controller khong dung `dto_old`.
- Nguyen nhan: `GmailNotifier` chi co overload cu nhan `dto_old.Booking`, nen controller phai dung DTO cu lam adapter.
- File da sua: `src/java/controller/SlotOperationalStateController.java`, `src/java/utils/GmailNotifier.java`
- Noi dung sua: them overload notifier nhan field don gian, controller goi overload moi thay vi tao `dto_old.Booking`.
- Lenh kiem tra: `rg -n "dao_old|dto_old|jakarta\\." src/java/controller` va `ant clean dist`
- Ket qua: controller package khong con `dao_old`, `dto_old` hoac `jakarta`.

## 6. Nhung dieu khong nen lam

- Khong dung `git reset --hard`.
- Khong force push.
- Khong xoa code chi de build thanh cong.
- Khong doi `javax` sang `jakarta` khi dang chay Tomcat 9.
- Khong commit password trong `persistence.xml`.
- Khong commit `build/`, `dist/`, `node_modules/`.
- Khong chon toan bo ours/theirs khi chua review conflict.
- Khong them secret Tomcat, DB, API key vao source code.
- Khong sua endpoint mot phia neu chua doi ca frontend/backend va mapping docs.

## 7. Checklist truoc khi commit va push

- `git status` sach hoac biet ro file nao con chua commit.
- Khong con conflict marker: `rg -n "^(<<<<<<<|=======|>>>>>>>)" .`
- Backend build thanh cong: `ant clean dist`.
- Tomcat deploy thanh cong hoac ghi ro ly do chua deploy duoc.
- React build thanh cong: `npm.cmd run build` trong `SmartParking`.
- Khong co secret/password/API key moi trong diff.
- Endpoint va role access da doi chieu voi `docs/API-to-Page-Mapping.md`.
- Xem lai `git diff --stat` va `git diff --check` truoc khi commit.
