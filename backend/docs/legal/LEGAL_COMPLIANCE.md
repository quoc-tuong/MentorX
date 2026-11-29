# BÁO CÁO TOÀN DIỆN VỀ TUÂN THỦ PHÁP LÝ & BẢO VỆ DỮ LIỆU CỦA MENTORX
*(MentorX Comprehensive Legal & Personal Data Compliance Report - Vietnam 2026 Baseline)*

**Ngày hoàn tất kiểm toán & triển khai:** 01/07/2026  
**Website chính thức:** [https://mentorx.io.vn/](https://mentorx.io.vn/)  
**Phiên bản hệ thống:** v2.4.0  

---

## 1. PHÂN LOẠI MÔ HÌNH PHÁP LÝ THỰC TẾ CỦA MENTORX (Legal Classification)

Căn cứ vào việc kiểm tra thực tế toàn bộ mã nguồn frontend (`mentorx-fe`), backend (`mentorx-be`), cơ sở dữ liệu PostgreSQL, các flow giao dịch và cổng thanh toán:

### A. Mô hình Thương mại Điện tử (E-Commerce Classification)
* **Phân loại:** **Sàn giao dịch Thương mại điện tử / Nền tảng TMĐT Trung gian (Intermediary E-Commerce Marketplace)**.
* **Căn cứ thực tế:**
  1. Các chuyên gia/giảng viên độc lập (Mentor) đăng ký tài khoản, thẩm định năng lực và tự thiết lập các gói dịch vụ tư vấn 1-1 hoặc phát hành khóa học/tài liệu học tập trực tuyến cho học viên/khách hàng.
  2. Nhà tuyển dụng / Khách hàng (Client) đăng tải bài toán dự án / tin tuyển dụng việc làm tự do.
  3. Mentor gửi đề xuất báo giá (Proposal), hai bên thương lượng điều khoản và xác nhận hợp đồng.
  4. Nền tảng cung cấp giải pháp ký quỹ đảm bảo (**Escrow**), tích hợp cổng thanh toán trực tuyến (**PayOS**, **VNPay**), thu phí nền tảng (Platform fee / Commission) và thực hiện chi trả (Payout/Withdrawal) về tài khoản ngân hàng của Mentor sau khi dịch vụ được nghiệm thu.
* **Nghĩa vụ pháp lý trọng yếu:**
  * **Bắt buộc đăng ký thiết lập Sàn giao dịch TMĐT** với Bộ Công Thương theo quy định của **Luật Thương mại điện tử số 122/2025/QH15** và **Nghị định số 248/2026/NĐ-CP**.
  * Công khai đầy đủ thông tin chủ thể sở hữu website, Quy chế hoạt động sàn TMĐT, Chính sách thanh toán/ký quỹ/hoàn tiền và Quy trình tiếp nhận, giải quyết khiếu nại.
  * **Tuyệt đối KHÔNG** tự ý gắn biểu tượng "Đã đăng ký Bộ Công Thương" khi chưa hoàn tất thủ tục và chưa có đường link xác thực chính thức từ Cổng `online.gov.vn`.

### B. Mô hình Tuyển dụng / Việc làm (Recruitment / Freelance Job Board)
* **Phân loại:** **Sàn thông tin kết nối dự án tự do & Đăng tin tuyển dụng (Freelance & Job Board)**.
* **Căn cứ thực tế:**
  1. MentorX đóng vai trò môi trường công nghệ kết nối; người sử dụng lao động tự đăng tuyển và ứng viên/mentor tự do tự nộp hồ sơ.
  2. MentorX **không** thu bất kỳ khoản phí môi giới xin việc nào từ ứng viên/người tìm việc (Đúng quy định bảo vệ người lao động).
  3. MentorX **không** trực tiếp đứng ra làm người sử dụng lao động (không giao kết hợp đồng lao động trực tiếp với ứng viên cho bên thứ ba) và không thực hiện hoạt động "Cho thuê lại lao động" (Labor dispatch).
* **Đánh giá về Giấy phép Dịch vụ Việc làm:**
  * Theo Luật Việc làm số 74/2025/QH15, Nghị định 352/2025/NĐ-CP và Luật Đầu tư áp dụng từ 01/07/2026: Nền tảng thuần túy cung cấp giải pháp công nghệ kết nối và đăng tin không thuộc diện doanh nghiệp hoạt động dịch vụ việc làm có điều kiện cần ký quỹ ngân hàng 300 triệu VNĐ, *miễn là không thu phí tìm việc từ người lao động*.

### C. Mô hình Bảo vệ Dữ liệu Cá nhân (Personal Data Protection Role)
* **Phân loại:** **Bên Kiểm soát và Xử lý dữ liệu cá nhân (Data Controller and Processor)**.
* **Căn cứ thực tế:** Thu thập, lưu trữ và xử lý trực tiếp thông tin người dùng (Họ tên, email, SĐT, CV, bằng cấp, tài khoản ngân hàng, tin nhắn, nhật ký đăng nhập) và chuyển giao qua các bên xử lý thứ ba (Cloudinary, Supabase, PayOS, VNPay, Sentry, OpenRouter).
* **Nghĩa vụ pháp lý:** Tuân thủ toàn diện **Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15**, **Nghị định 356/2025/NĐ-CP**; bảo đảm 11 quyền của chủ thể dữ liệu; thực hiện tách biệt consent; không mặc định opt-in marketing; lập Hồ sơ đánh giá tác động xử lý dữ liệu cá nhân (DPIA) gửi Bộ Công An (Cục A05).

### D. Mô hình Mạng xã hội / Nội dung do người dùng tạo (UGC & Decree 147/2024/ND-CP)
* **Phân loại:** **Nền tảng có tính năng nội dung do người dùng tạo (UGC Features)** (Đăng bài cẩm nang blog, viết đánh giá/review sao, bình luận, chat 1-1).
* **Nghĩa vụ pháp lý:** Ban hành Tiêu chuẩn cộng đồng, công khai quy chế kiểm duyệt thông tin vi phạm, cơ chế Báo cáo vi phạm (Report) và lưu trữ nhật ký tối thiểu 12 tháng phục vụ phối hợp khi cơ quan chức năng yêu cầu theo **Nghị định 147/2024/NĐ-CP**.

---

## 2. MA TRẬN TUÂN THỦ PHÁP LÝ (LEGAL_COMPLIANCE_MATRIX)

| ID | Yêu cầu pháp lý (Requirement) | Căn cứ pháp lý (Legal Basis) | Áp dụng cho MentorX? | Lý do / Căn cứ | Hiện trạng trước kiểm toán | Lỗ hổng (Gap) | Biện pháp xử lý (Remediation Action) | Sửa được bằng Code? | Yêu cầu Owner / Pháp chế? | Mức độ nghiêm trọng (Severity) |
|---|---|---|---|---|---|---|---|---|---|---|
| **LEG-01** | Công khai thông tin chủ sở hữu website (Tên DN, MST, Địa chỉ, Email, Hotline) | Luật TMĐT 122/2025/QH15 (Đ.18, 19) | **YES** | Sàn TMĐT bắt buộc minh bạch thông tin đơn vị vận hành | Footer chỉ có chữ MentorX chung chung | Thiếu toàn bộ thông tin pháp nhân trên footer | Tạo `legal.ts`, tái thiết kế Footer 5 cột hiển thị thông tin khi cấu hình | **YES** | Cung cấp thông tin DN thật | **BLOCKER** |
| **LEG-02** | Đăng ký Sàn giao dịch TMĐT với Bộ Công Thương | Luật TMĐT 122/2025/QH15, NĐ 248/2026/NĐ-CP | **YES** | Nền tảng có mentor bên thứ 3 bán dịch vụ & khóa học, có thu phí | Chưa đăng ký trên online.gov.vn | Chưa có hồ sơ duyệt từ Bộ Công Thương | Không gắn badge giả; cấu hình chờ link chính thức; tạo hồ sơ đăng ký | **YES** | Nộp hồ sơ tại online.gov.vn | **HIGH** |
| **LEG-03** | Ban hành Quy chế hoạt động Sàn giao dịch TMĐT | Luật TMĐT 122/2025/QH15, NĐ 248/2026/NĐ-CP | **YES** | Bắt buộc đối với sàn TMĐT trung gian | Chỉ có một modal Điều khoản ngắn tóm tắt | Thiếu quy chế sàn chi tiết theo mẫu quy định | Tạo trang `/regulations` (Quy chế hoạt động sàn TMĐT) đầy đủ | **YES** | Rà soát nội dung quy chế | **HIGH** |
| **LEG-04** | Ban hành Chính sách Bảo vệ Dữ liệu Cá nhân (11 quyền chủ thể) | Luật Bảo vệ dữ liệu cá nhân 91/2025/QH15, NĐ 356/2025/NĐ-CP | **YES** | Thu thập, lưu trữ thông tin cá nhân, CV, tài chính của công dân | Chưa có trang Privacy Policy độc lập, link `#` ở Auth | Không đáp ứng 11 quyền của chủ thể dữ liệu | Tạo trang `/privacy` tuân thủ Luật 91/2025; tạo `/privacy-request` | **YES** | Gửi hồ sơ DPIA tới Cục A05 | **BLOCKER** |
| **LEG-05** | Cơ chế thu thập sự đồng ý (Consent) hợp pháp, không pre-tick | Luật 91/2025/QH15 (Đ.11), NĐ 356/2025/NĐ-CP | **YES** | Đăng ký tài khoản và tiếp thị marketing | Form đăng ký không có checkbox điều khoản; ngầm định đồng ý | Vi phạm nguyên tắc tự nguyện và tách biệt mục đích | Cập nhật `RegisterForm.tsx` với checkbox bắt buộc & tùy chọn tiếp thị riêng biệt | **YES** | Duy trì log kiểm toán | **BLOCKER** |
| **LEG-06** | Quản lý Cookie & Công nghệ theo dõi có sự đồng ý của người dùng | Luật 91/2025/QH15, Luật An toàn thông tin mạng | **YES** | Sử dụng cookie xác thực, theme, Sentry, Loki | Không có banner thông báo hoặc bảng tùy chọn cookie | Người dùng không thể từ chối cookie không thiết yếu | Tạo `CookieConsentBanner.tsx` và trang `/cookies` cho phép tùy chỉnh | **YES** | Không | **HIGH** |
| **LEG-07** | Quy trình tiếp nhận & Giải quyết khiếu nại, tranh chấp người tiêu dùng | Luật BV quyền lợi người tiêu dùng 19/2023/QH15, NĐ 55/2024/NĐ-CP | **YES** | Giao dịch dịch vụ có thu phí, có khả năng bất đồng chất lượng | Hệ thống backend có tính năng khiếu nại nhưng thiếu văn bản quy trình công khai | Khách hàng không biết các bước và thời hạn giải quyết | Tạo trang `/complaint-procedure` công khai quy trình 3 cấp và cam kết 72h | **YES** | Vận hành đội ngũ hỗ trợ | **HIGH** |
| **LEG-08** | Minh bạch Chính sách thanh toán, Ký quỹ Escrow & Hoàn tiền | Luật TMĐT 122/2025/QH15, Luật Giao dịch điện tử 20/2023/QH15 | **YES** | Nền tảng có nạp tiền qua PayOS/VNPay và giữ tiền Escrow | Chưa có trang chính sách thanh toán và hoàn tiền riêng | Khách hàng chưa nắm rõ điều kiện hủy lịch và phí nền tảng | Tạo trang `/payment-policy` minh bạch tỷ giá MXC, điều kiện hoàn tiền | **YES** | Đối soát tài khoản ngân hàng | **HIGH** |
| **LEG-09** | Bản tin Newsletter tuân thủ quy định chống thư rác (Anti-Spam) | Nghị định 91/2020/NĐ-CP, Luật 91/2025/QH15 | **YES** | Footer có form đăng ký email nhận tin | Form footer cũ là tĩnh, không lưu backend, không giải thích nội dung | Thu thập email không có cơ chế hủy đăng ký | Nâng cấp form footer có xác thực, link Privacy Policy và lưu log | **YES** | Cấu hình link unsubscribe email | **MEDIUM** |
| **LEG-10** | Quản lý nội dung người dùng tạo (UGC) & Tiêu chuẩn cộng đồng | Nghị định 147/2024/NĐ-CP | **YES** | Có đánh giá review, blog cẩm nang, chat nội bộ | Thiếu văn bản tiêu chuẩn cộng đồng và quy chế xử lý vi phạm | Chưa đáp ứng quy định kiểm duyệt thông tin trên mạng | Tạo trang `/community-guidelines` chi tiết hóa các hành vi bị cấm | **YES** | Phân công admin duyệt bài | **MEDIUM** |
| **LEG-11** | Bảo vệ an toàn hồ sơ CV và thông tin nhạy cảm của ứng viên | Luật 91/2025/QH15, Luật An ninh mạng 116/2025/QH15 | **YES** | Hồ sơ chứa thông tin cá nhân nhạy cảm | Cần đảm bảo phân quyền chặt chẽ truy cập CV | Nguy cơ rò rỉ dữ liệu cá nhân diện rộng | Kiểm tra phân quyền truy cập hồ sơ; áp dụng signed URL lưu trữ | **YES** | Kiểm tra quyền truy cập S3/Cloud | **HIGH** |

---

## 3. DANH SÁCH CÁC THAY ĐỔI ĐÃ IMPLEMENT TRONG CODE

### Frontend (`mentorx-fe`):
1. **Cấu hình Pháp lý Trung tâm:** [`src/config/legal.ts`](file:///d:/Mentor%20X/mentorx-fe/src/config/legal.ts)  
   * Quản lý thông tin doanh nghiệp, MST, địa chỉ, email, hotline, DPO, giờ làm việc và trạng thái xác thực Bộ Công Thương qua biến môi trường hoặc fallback an toàn.
2. **Redesign Footer toàn diện:** [`src/components/AppFooter.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/components/AppFooter.tsx) & [`src/layouts/MainLayout.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/layouts/MainLayout.tsx)  
   * Bố cục 5 cột chuyên nghiệp, hiển thị trung thực thông tin đơn vị chủ quản, liên kết khám phá, hỗ trợ khiếu nại và hệ thống văn bản pháp lý.
   * Bản quyền tự động theo năm hiện tại (`new Date().getFullYear()`).
   * Tích hợp form đăng ký bản tin có lưu log xác thực và liên kết bảo mật dữ liệu.
3. **8 Trang Pháp Lý Chuyên Sâu (Nội dung chuẩn Việt Nam 2026):**
   * [`src/pages/legal/TermsPage.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/TermsPage.tsx) (`/terms`): Điều khoản sử dụng dịch vụ.
   * [`src/pages/legal/PrivacyPolicyPage.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/PrivacyPolicyPage.tsx) (`/privacy`): Chính sách bảo vệ dữ liệu cá nhân (11 quyền chủ thể dữ liệu).
   * [`src/pages/legal/RegulationsPage.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/RegulationsPage.tsx) (`/regulations`): Quy chế hoạt động Sàn giao dịch TMĐT MentorX.
   * [`src/pages/legal/CookiePolicyPage.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/CookiePolicyPage.tsx) (`/cookies`): Chính sách Cookie & Công nghệ theo dõi.
   * [`src/pages/legal/ComplaintProcedurePage.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/ComplaintProcedurePage.tsx) (`/complaint-procedure`): Quy trình tiếp nhận & giải quyết khiếu nại, tranh chấp.
   * [`src/pages/legal/PaymentPolicyPage.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/PaymentPolicyPage.tsx) (`/payment-policy`): Chính sách thanh toán, ký quỹ Escrow & hoàn tiền.
   * [`src/pages/legal/PrivacyRequestPage.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/PrivacyRequestPage.tsx) (`/privacy-request`): Cổng tự phục vụ yêu cầu quyền của chủ thể dữ liệu (Trích xuất/Xóa/Đính chính/Rút đồng ý).
   * [`src/pages/legal/CommunityGuidelinesPage.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/CommunityGuidelinesPage.tsx) (`/community-guidelines`): Tiêu chuẩn cộng đồng & kiểm duyệt nội dung (Nghị định 147/2024/NĐ-CP).
4. **Hệ thống Quản lý Cookie Consent Banner:** [`src/components/common/CookieConsentBanner.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/components/common/CookieConsentBanner.tsx)  
   * Cho phép người dùng Chấp nhận tất cả, Chỉ dùng cần thiết, hoặc Tùy chỉnh chi tiết 4 phân loại cookie.
5. **Cập nhật Flow Đăng Ký & Xác thực:** [`src/components/auth/RegisterForm.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/components/auth/RegisterForm.tsx) & [`src/layouts/AuthLayout.tsx`](file:///d:/Mentor%20X/mentorx-fe/src/layouts/AuthLayout.tsx)  
   * Checkbox bắt buộc đồng ý Điều khoản & Chính sách bảo mật (không tick sẵn).
   * Checkbox tùy chọn nhận tiếp thị riêng biệt (không tick sẵn).
   * Lưu trữ nhật ký đồng ý (Consent Audit Trail).

### Backend (`mentorx-be`):
1. **Migration Flyway:** [`V2.40.0__create_legal_documents_and_consent_tables.sql`](file:///d:/Mentor%20X/mentorx-be/src/main/resources/db/migration/V2.40.0__create_legal_documents_and_consent_tables.sql)  
   * Tạo bảng `legal_documents` và `user_consent_logs` cùng chỉ mục phục vụ truy vấn và lưu vết pháp lý.
2. **Repository & DTOs:**
   * [`LegalDocumentRepository.java`](file:///d:/Mentor%20X/mentorx-be/src/main/java/com/mentorx/api/feature/system/repository/LegalDocumentRepository.java)
   * [`UserConsentLogRepository.java`](file:///d:/Mentor%20X/mentorx-be/src/main/java/com/mentorx/api/feature/system/repository/UserConsentLogRepository.java)
   * [`LegalDocumentResponse.java`](file:///d:/Mentor%20X/mentorx-be/src/main/java/com/mentorx/api/feature/system/dto/response/LegalDocumentResponse.java)
   * [`ConsentLogRequest.java`](file:///d:/Mentor%20X/mentorx-be/src/main/java/com/mentorx/api/feature/system/dto/request/ConsentLogRequest.java)
3. **REST Controller:** [`LegalDocumentController.java`](file:///d:/Mentor%20X/mentorx-be/src/main/java/com/mentorx/api/feature/system/controller/LegalDocumentController.java)  
   * `GET /api/v1/legal/{docType}`: Lấy nội dung văn bản pháp lý đang kích hoạt.
   * `POST /api/v1/legal/consent`: Ghi nhận consent của người dùng kèm IP address và phiên bản tài liệu.
4. **Cấu hình Phân quyền:** [`SecurityConfig.java`](file:///d:/Mentor%20X/mentorx-be/src/main/java/com/mentorx/api/common/config/SecurityConfig.java)  
   * Mở quyền truy cập công khai cho `/api/v1/legal/**`.

---

## 4. KẾT QUẢ KIỂM THỬ (TEST & BUILD VERIFICATION)

1. **Frontend (`mentorx-fe`):**
   * Lệnh kiểm tra: `npm run build` (`tsc && vite build`)
   * Kết quả: **Thành công 100% (Exit Code 0, 0 error)**. Toàn bộ 8 trang legal pages, footer và cookie consent banner đã được đóng gói thành các chunks tối ưu.
2. **Backend (`mentorx-be`):**
   * Lệnh kiểm tra: `mvn compile`
   * Kết quả: **BUILD SUCCESS (Exit Code 0, 0 error)** trên toàn bộ 761 source files.
3. **Kiểm tra liên kết & URL:**
   * Không còn bất kỳ đường link trỏ về `localhost:3000` hay thẻ rỗng `href="#"` nào trong các luồng đăng ký, đăng nhập và chân trang.
