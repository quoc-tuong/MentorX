# DANH MỤC DỮ LIỆU CÁ NHÂN & QUY TRÌNH XỬ LÝ DỮ LIỆU CỦA MENTORX
*(MentorX Personal Data Inventory & Data Flow Architecture)*

**Căn cứ pháp lý:** Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15 & Nghị định số 356/2025/NĐ-CP  
**Bên Kiểm soát và Xử lý Dữ liệu:** MentorX Platform  

---

## 1. BẢNG KIỂM KÊ DỮ LIỆU CÁ NHÂN (PERSONAL DATA INVENTORY)

| Danh mục dữ liệu (Data Category) | Dữ liệu cụ thể thu thập | Nguồn thu thập (Source) | Mục đích xử lý (Purpose) | Hành vi xử lý (Processing Actions) | Cơ sở pháp lý theo Luật 91/2025 | Nơi lưu trữ (Storage Location) | Bên thứ ba xử lý (Subprocessor) | Chuyển ra nước ngoài? | Thời hạn lưu trữ (Retention) | Hành vi khi người dùng yêu cầu xóa (Deletion Behavior) |
|---|---|---|---|---|---|---|---|---|---|---|
| **1. Dữ liệu tài khoản cơ bản** | Họ và tên, Email, SĐT, Mật khẩu đã băm (Argon2/BCrypt), Ảnh avatar, Giới tính, Ngày sinh | Người dùng tự cung cấp khi đăng ký | Định danh tài khoản, gửi mã xác thực email, liên hệ hỗ trợ | Thu thập, ghi, mã hóa, lưu trữ, truy xuất | Sự đồng ý (Consent) rõ ràng của chủ thể dữ liệu | Cơ sở dữ liệu PostgreSQL (Supabase / Self-hosted) | Supabase, Gmail SMTP | Có (Máy chủ cơ sở dữ liệu Supabase) | Trong suốt thời gian tài khoản hoạt động | Xóa vĩnh viễn hoặc ẩn danh hóa trong vòng 30 ngày |
| **2. Dữ liệu xác thực OAuth** | Google ID, GitHub ID, Email OAuth, Tên hiển thị | Nhận từ Google/GitHub API khi người dùng chọn Social Login | Xác thực đăng nhập nhanh không cần mật khẩu | Thu thập, so khớp, tạo phiên JWT | Sự đồng ý khi bấm nút Social Login | Bảng `user_oauth_providers` trong PostgreSQL | Google, GitHub | Có (Máy chủ Google / GitHub OAuth) | Cùng thời hạn với tài khoản người dùng | Xóa liên kết OAuth và xóa bản ghi định danh |
| **3. Dữ liệu Hồ sơ Năng lực (CV & Profile)** | Tệp tin CV (PDF/Word), Học vấn, Kinh nghiệm, Kỹ năng, Chứng chỉ chuyên môn, Portfolio links | Người dùng / Ứng viên / Mentor tự tải lên | Kết nối tuyển dụng việc làm, xác thực năng lực Mentor | Tải lên, lưu trữ, hiển thị cho nhà tuyển dụng / học viên | Sự đồng ý & Thực hiện thỏa thuận dịch vụ | Cloudinary Object Storage / Private Bucket | Cloudinary | Có (Máy chủ Cloudinary CDN) | Theo nhu cầu sử dụng của người dùng | Xóa tệp tin trên Cloudinary và xóa liên kết hồ sơ |
| **4. Dữ liệu Tài chính & Rút tiền** | Tên chủ tài khoản, Số tài khoản ngân hàng, Tên ngân hàng, Mã VietQR | Mentor cung cấp trong mục Cài đặt thanh toán | Chi trả thù lao (Payout) cho Mentor sau khi hoàn thành buổi tư vấn/dự án | Lưu trữ, đối soát, tạo lệnh chuyển khoản ngân hàng | Thực hiện hợp đồng & Nghĩa vụ thuế, tài chính | Bảng `user_bank_accounts` trong PostgreSQL | Ngân hàng nhận tiền (VietinBank, VCB, v.v.) | Không (Ngân hàng nội địa Việt Nam) | 10 năm theo Luật Kế toán và Quản lý thuế | Ẩn danh trong UI; lưu vết mã giao dịch kế toán bắt buộc |
| **5. Dữ liệu Giao dịch Nạp tiền & Ký quỹ** | Mã giao dịch, Số tiền, Thời gian, Trạng thái đơn hàng, Số dư ví MXC | Phát sinh tự động khi nạp tiền qua cổng PayOS / VNPay | Ký quỹ Escrow bảo vệ quyền lợi người mua và người bán | Ghi sổ nhật ký kép (Double-entry ledger), đối soát giao dịch | Thực hiện hợp đồng giao dịch TMĐT | Bảng `wallet_transactions`, `escrow_records` | PayOS, VNPay | Không (Cổng thanh toán đặt tại Việt Nam) | 10 năm theo Luật Kế toán và Thuế | Bắt buộc lưu trữ lịch sử kế toán, không được xóa tùy tiện |
| **6. Dữ liệu Tương tác & Tin nhắn** | Nội dung tin nhắn chat 1-1, tệp đính kèm trao đổi, đánh giá (Review), Sao xếp hạng (1-5 sao) | Người dùng tạo ra trong quá trình sử dụng | Trao đổi yêu cầu dự án, đánh giá uy tín chất lượng | Truyền tải thời gian thực (WebSocket), lưu trữ lịch sử | Thực hiện dịch vụ & Tiêu chuẩn cộng đồng | Bảng `chat_messages`, `reviews` | Redis (Cache), PostgreSQL | Có (Nếu máy chủ DB đặt tại cloud quốc tế) | 03 năm kể từ ngày phát sinh tin nhắn | Xóa mềm tin nhắn khi 2 bên yêu cầu; ẩn danh review |
| **7. Dữ liệu Khiếu nại & Tranh chấp** | Nội dung khiếu nại, bằng chứng tranh chấp (ảnh chụp màn hình, tài liệu) | Người dùng cung cấp khi mở Dispute | Ban Quản trị hòa giải và phân xử tranh chấp ký quỹ Escrow | Tiếp nhận, thẩm định, lưu trữ hồ sơ vụ việc | Luật Bảo vệ quyền lợi người tiêu dùng 19/2023 | Bảng `complaints`, `disputes` | Không chia sẻ bên thứ 3 trừ cơ quan pháp luật | Không | 05 năm phục vụ đối soát pháp lý | Lưu trữ theo hồ sơ vụ việc pháp lý |
| **8. Dữ liệu Kỹ thuật & An ninh mạng** | Địa chỉ IP, User-Agent, Thời gian truy cập, Token phiên (Refresh Token HttpOnly), Vết lỗi (Stack trace) | Thu thập tự động từ kết nối mạng và trình duyệt | Phòng chống gian lận, chống tấn công DDoS, khắc phục sự cố code | Ghi log, phân tích cảnh báo an ninh mạng | Luật An ninh mạng 116/2025 & NĐ 147/2024 | Grafana Loki, Sentry Error Tracking | Sentry, Grafana Cloud | Có (Máy chủ Sentry / Grafana Cloud) | 12 tháng theo Luật An ninh mạng | Tự động xóa xoay vòng (Log rotation) sau 12 tháng |
| **9. Nhật ký Chấp thuận (Consent Logs)** | User ID, Phiên bản điều khoản, Thời gian đồng ý, Địa chỉ IP | Ghi nhận tự động khi người dùng đăng ký hoặc đổi tùy chọn cookie | Làm bằng chứng tuân thủ khi cơ quan bảo vệ dữ liệu kiểm tra | Ghi nhận bất biến (Append-only logging) | Luật 91/2025/QH15 (Đ.11) & NĐ 356/2025 | Bảng `user_consent_logs` trong PostgreSQL | Không | Không | 05 năm kể từ ngày đồng ý | Lưu vết phục vụ kiểm toán tuân thủ |

---

## 2. DANH SÁCH BÊN THỨ BA TIẾP NHẬN & XỬ LÝ DỮ LIỆU (SUBPROCESSORS)

| Tên dịch vụ bên thứ ba | Vai trò trong hệ thống MentorX | Dữ liệu chia sẻ | Vị trí máy chủ / Region | Biện pháp bảo đảm an toàn dữ liệu |
|---|---|---|---|---|
| **PayOS** (`payos.vn`) | Cổng thanh toán trực tuyến VietQR | Mã đơn hàng, Số tiền thanh toán | Việt Nam | Mã hóa TLS 1.3, Chứng thực chữ ký số HMAC-SHA256 |
| **VNPay** (`vnpayment.vn`) | Cổng thanh toán trực tuyến Napas / Thẻ | Mã đơn hàng, Số tiền, IP khách hàng | Việt Nam | Chuẩn bảo mật quốc tế PCI-DSS Level 1 |
| **Cloudinary** (`cloudinary.com`) | Lưu trữ tệp tin media, ảnh đại diện, chứng chỉ | Ảnh, tệp tài liệu được người dùng tải lên | Hoa Kỳ / EU / CDN Toàn cầu | Truy cập bảo mật HTTPS, Signed URLs cho tài liệu riêng tư |
| **Supabase PostgreSQL** | Cơ sở dữ liệu quan hệ chính | Toàn bộ bảng dữ liệu người dùng | Singapore / AWS Region | Mã hóa dữ liệu khi nghỉ (Encryption at Rest - AES-256) |
| **Sentry** (`sentry.io`) | Giám sát và ghi nhận lỗi phần mềm | Mã lỗi, Stack trace, Thông tin trình duyệt (IP & Email được mask/ẩn danh) | Hoa Kỳ / EU | Tuân thủ GDPR / SOC-2 Type II, tự động làm mờ PII nhạy cảm |
| **OpenRouter AI** | Trợ lý hỗ trợ học tập và định hướng nghề nghiệp | Câu hỏi / Prompt người dùng nhập vào trợ lý AI | Hoa Kỳ | Dữ liệu không được dùng để huấn luyện mô hình (Zero Data Retention) |
| **Gmail SMTP** | Máy chủ gửi email xác thực và đặt lại mật khẩu | Địa chỉ email người nhận, Mã OTP xác thực | Toàn cầu (Google Infrastructure) | Mã hóa STARTTLS / TLS |

---

## 3. QUY TRÌNH THỰC HIỆN QUYỀN CỦA CHỦ THỂ DỮ LIỆU

Nhằm bảo đảm 11 quyền của chủ thể dữ liệu theo Điều 9 Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15:
1. **Truy cập & Tự điều chỉnh:** Người dùng có thể xem và chỉnh sửa thông tin cá nhân bất kỳ lúc nào tại mục `Cài đặt hồ sơ` (`/profile/settings`).
2. **Yêu cầu Trích xuất & Xóa dữ liệu:** Người dùng gửi yêu cầu qua biểu mẫu trực tuyến tại [`/privacy-request`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/PrivacyRequestPage.tsx) hoặc gửi email tới `privacy@mentorx.io.vn`.
3. **Thời hạn xử lý:** Bộ phận DPO của MentorX cam kết phản hồi và hoàn tất yêu cầu trong thời hạn không quá **72 giờ làm việc** kể từ thời điểm xác thực danh tính người yêu cầu.
