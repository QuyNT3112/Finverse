# FINVERSE — Trợ lý Tài chính Cá nhân Ứng dụng AI

Ứng dụng web quản lý tài chính cá nhân thông minh theo kiến trúc **Layered Modular Monolith (Client–Server)**, tách biệt hoàn toàn giữa **tính toán tất định (Deterministic Java/SQL)** và **AI (Google Gemini + Pollinations AI fallback miễn phí)**, áp dụng cơ chế kiểm duyệt con người (`DRAFT` → `CONFIRMED`) trên mọi luồng nhập liệu tự động.

---

## 1. Ngăn xếp công nghệ (Tech Stack)

- **Backend (`/backend`)**: Java 17+, Spring Boot 3.4, Spring Web, Spring Security (JWT + BCrypt), Spring Data JPA, Validation, OpenCSV, Apache POI (`.xlsx`), Tess4J (Tesseract OCR), Spring `RestClient`.
- **Frontend (`/frontend`)**: React 19, TypeScript, Vite, Tailwind CSS, Recharts, Lucide Icons, Axios.
- **Database**: SQLite (`./finverse.db`, mặc định cho local dev) hoặc PostgreSQL 16 (production / Docker).
- **AI Orchestrator (Backend-only)**:
  - Ưu tiên 1: **Google Gemini API** (khi có `GEMINI_API_KEY` trong `.env`).
  - Ưu tiên 2: **Pollinations AI** (`https://text.pollinations.ai/openai`, miễn phí, không cần API key, không cần tải về máy).
  - Ưu tiên 3: **Fallback tất định** bằng Java (khớp từ khóa & tổng hợp số liệu).
- **Containerization**: Docker & Docker Compose (`postgres-db`, `backend-api`, `frontend-web` Nginx reverse proxy).

---

## 2. Toàn bộ các chức năng (Từ nhỏ đến lớn)

### A. Nền tảng, Bảo mật & Dữ liệu mẫu
- **Đăng ký & Đăng nhập JWT (`BCrypt`)**: Cô lập dữ liệu tuyệt đối theo `user_id` trên mọi API.
- **Tự động khởi tạo dữ liệu mặc định**: Tự tạo bộ 14 danh mục Thu/Chi (`DefaultCategorySeeder`) và 3 ví mặc định (`DefaultWalletSeeder`) khi đăng ký mới.
- **Tài khoản Demo & Dữ liệu mẫu**: Tự động seed `demo@finverse.vn` / `Demo@12345` (`DemoDataSeeder`), kèm [sample_transactions.csv](sample_transactions.csv) (20 giao dịch chuẩn) và [test_saoke_khong_chuan.csv](test_saoke_khong_chuan.csv) (sao kê ngân hàng không chuẩn).
- **Lưu trữ bền vững**: Toàn bộ giao dịch, ví, ngân sách, mục tiêu tiết kiệm, đợt import và lịch sử chat/cảnh báo AI được lưu trong cơ sở dữ liệu (`finverse.db` / PostgreSQL).

### B. Chức năng lớn 1: Tổng quan Tài chính (Dashboard — `/dashboard`)
- **3 thẻ KPI cốt lõi**: Tổng Thu, Tổng Chi, Số dư kỳ hiện tại (lọc theo tháng `YYYY-MM`, chỉ tính giao dịch `CONFIRMED`).
- **So sánh cùng kỳ tháng trước (MoM %)**: Hiển thị tỷ lệ `%` tăng/giảm Thu và Chi so với tháng liền trước.
- **Tỷ lệ tiết kiệm (Savings Rate %)** & **Dự báo chi cuối tháng (Projected Spend)** dựa trên tốc độ chi trung bình/ngày hiện tại.
- **Tổng tài sản ròng (Net Worth)** & **Số dư từng ví/nguồn tiền**.
- **Biểu đồ Recharts**: Cơ cấu chi tiêu theo danh mục (Pie Chart) và so sánh Thu – Chi 6 tháng gần nhất (Bar Chart).
- **Top 5 khoản chi lớn nhất trong kỳ** & **Danh sách cảnh báo ngân sách nổi bật**.

### C. Chức năng lớn 2: Quản lý Giao dịch, Nhập liệu Thông minh & Tự động hóa (`/transactions`)
- **CRUD giao dịch thủ công**: Thêm, sửa, xóa, gắn danh mục và ví nguồn tiền; lọc theo từ khóa, loại (`INCOME`/`EXPENSE`/`TRANSFER`), danh mục, trạng thái (`DRAFT`/`CONFIRMED`), khoảng ngày và phân trang.
- **Quản lý Danh mục tùy chỉnh**: Thêm/xóa danh mục Thu/Chi riêng kèm icon.
- **Tách giao dịch (Split Transaction)**: Chia 1 giao dịch lớn thành nhiều phần với danh mục và ghi chú khác nhau mà vẫn giữ nguyên tổng tiền và số dư ví.
- **Xuất CSV (Export CSV)**: Tải xuống danh sách giao dịch hiện tại chuẩn UTF-8 BOM mở trực tiếp bằng Excel.
- **Nhập liệu thông minh & OCR (`CSV`, `XLSX`, `JPG/PNG`, `PDF`)**:
  - Hỗ trợ tải [template CSV mẫu](sample_transactions.csv) và tùy chỉnh ánh xạ cột.
  - **AI tự chuẩn hóa sao kê không đúng chuẩn**: Tự động nhận diện và chuẩn hóa các file sao kê có dòng tiêu đề ngân hàng thừa, cột Phát sinh Nợ/Có tách riêng, định dạng ngày lạ về chuẩn giao dịch `DRAFT`.
  - **OCR hóa đơn ảnh/PDF**: Dùng Tesseract OCR + AI bóc tách giao dịch.
  - **Phát hiện trùng lặp & Phân loại AI**: Tô vàng cảnh báo dòng nghi ngờ trùng với giao dịch `CONFIRMED` hiện có, gợi ý danh mục kèm điểm tin cậy (`%`).
  - **Bảng rà soát nháp (`DraftReviewModal`)** & **Lịch sử các đợt Import (`import_batches`)**: Duyệt, chỉnh sửa, chọn Giữ/Bỏ qua trước khi bấm **Xác nhận lưu**.
- **Giao dịch định kỳ hàng tháng (`RecurringRule`)**: Thiết lập các khoản thu/chi lặp lại theo ngày trong tháng (1–28), bật/tắt quy tắc và bấm **Tạo nháp đến hạn** để sinh giao dịch `DRAFT` chờ duyệt.

### D. Chức năng lớn 3: Ngân sách & Mục tiêu Tiết kiệm (`/budgets`)
- **Ngân sách theo danh mục & tháng**: Đặt hạn mức chi tiêu và ngưỡng cảnh báo (mặc định `90%`).
- **Thanh tiến độ trực quan**: Xanh (`< 75%`), Vàng (`75% - < ngưỡng`), Đỏ (`>= ngưỡng`).
- **Dự báo tốc độ tiêu (Burn-rate)**: Tính dự kiến chi cuối tháng và ước tính số ngày còn lại trước khi chạm trần ngân sách.
- **Sao chép ngân sách tháng trước**: Sao chép toàn bộ hạn mức từ tháng trước sang tháng đang xem chỉ với 1 nút bấm.
- **Cảnh báo tự động**: Tự động ghi log `ALERT` vào `ai_logs_alerts` khi giao dịch `CONFIRMED` đẩy mức chi chạm/vượt ngưỡng.
- **Mục tiêu tiết kiệm**: Theo dõi tiến độ, nạp thêm tiền tiết kiệm, tự động tính **Số tiền cần tiết kiệm mỗi tháng** theo hạn chót và hiển thị **Cột mốc tiến độ (Milestones 25% / 50% / 75% / 100%)**.

### E. Chức năng lớn 4: Trợ lý Tài chính AI (`/ai-assistant`)
- **Hỏi – đáp tài chính có kiểm soát (Grounded Q&A)**: Trả lời dựa hoàn toàn trên số liệu `CONFIRMED` (Thu/Chi, Ngân sách, Mục tiêu tiết kiệm, Số dư các ví) của chính người dùng trong kỳ `YYYY-MM`.
- **Chống bịa số liệu**: Tự động trả lời *"Chưa đủ dữ liệu giao dịch đã xác nhận trong kỳ này để phân tích."* khi kỳ được hỏi chưa có dữ liệu `CONFIRMED`.
- **Điểm sức khỏe tài chính (0–100)**: Chấm điểm tự động theo tỷ lệ tiết kiệm và mức độ tuân thủ ngân sách.
- **Chat-to-Transaction (Nhập nhanh bằng câu nói)**: Nhập câu tự nhiên như *"Sáng ăn phở 50k, trưa đổ xăng 80k"* → AI tách thành các giao dịch `DRAFT` để bấm **Xác nhận lưu** ngay trên khung chat.
- **Mô phỏng What-if & Câu hỏi gợi ý nhanh** + **Lưu & khôi phục toàn bộ lịch sử hội thoại** từ `ai_logs_alerts` khi tải lại trang.

### F. Chức năng lớn 5: Quản lý Đa Ví & Nguồn tiền (`/wallets`)
- **Quản lý nhiều nguồn tiền**: Hỗ trợ Tiền mặt (`CASH`), Tài khoản ngân hàng (`BANK`), Ví điện tử (`EWALLET`), Thẻ tín dụng (`CREDIT_CARD`).
- **Tổng tài sản ròng (Net Worth)** và tự động đồng bộ số dư ví khi tạo/sửa/xóa/xác nhận giao dịch `CONFIRMED`.
- **Chuyển khoản nội bộ (`TRANSFER`)**: Chuyển tiền giữa các ví (rút ATM, nạp MoMo, thanh toán thẻ) mà **không làm sai lệch Tổng Thu / Tổng Chi** trên Dashboard.

---

## 3. Hướng dẫn chạy dự án

### Chạy Local (Maven + Vite, mặc định SQLite)
```bash
# Terminal 1: Backend (cổng 8080)
cd backend
./mvnw spring-boot:run

# Terminal 2: Frontend (cổng 5173)
cd frontend
npm install
npm run dev
```
Truy cập: `http://localhost:5173` — Tài khoản demo: `demo@finverse.vn` / `Demo@12345`.

### Chạy bằng Docker Compose (PostgreSQL 16 + Nginx)
```bash
# Kiểm tra/chỉnh sửa .env (DB_PASSWORD, JWT_SECRET, GEMINI_API_KEY)
docker compose up --build
```
Truy cập: `http://localhost` (cổng `80`).
