# DANH MỤC CÁC CÔNG VIỆC PHÁP LÝ & HÀNH CHÍNH NGOÀI CODE CẦN THỰC HIỆN
*(MentorX Legal & Administrative Action Checklist for Owner / Legal Team)*

Tài liệu này tổng hợp toàn bộ các thông tin doanh nghiệp còn thiếu và các thủ tục hành chính với cơ quan nhà nước mà Chủ sở hữu website MentorX cần hoàn tất để đạt trạng thái tuân thủ pháp lý 100% tại Việt Nam.

---

## 1. THÔNG TIN DOANH NGHIỆP CẦN BỔ SUNG VÀO CONFIG (BLOCKER)

Hệ thống code đã sẵn sàng cơ chế đọc từ file cấu hình môi trường `.env` hoặc [`mentorx-fe/src/config/legal.ts`](file:///d:/Mentor%20X/mentorx-fe/src/config/legal.ts). Chủ sở hữu cần cung cấp các giá trị thực tế sau:

- [ ] **`[BLOCKER]` Tên Doanh nghiệp / Tổ chức sở hữu website:**  
  *Biến môi trường:* `VITE_LEGAL_ENTITY_NAME`  
  *Ví dụ:* `CÔNG TY CỔ PHẦN CÔNG NGHỆ MENTORX VIỆT NAM`
- [ ] **`[BLOCKER]` Mã số Doanh nghiệp / Mã số Thuế (Tax ID):**  
  *Biến môi trường:* `VITE_LEGAL_TAX_ID`  
  *Ví dụ:* `0110123456`
- [ ] **`[BLOCKER]` Địa chỉ trụ sở đăng ký kinh doanh:**  
  *Biến môi trường:* `VITE_LEGAL_REGISTERED_ADDRESS`  
  *Ví dụ:* `Tầng 5, Tòa nhà ABC, Số 123 Phố XYZ, Phường ..., Quận ..., TP. Hà Nội / TP. Hồ Chí Minh`
- [ ] **`[BLOCKER]` Người đại diện theo pháp luật:**  
  *Biến môi trường:* `VITE_LEGAL_REPRESENTATIVE`  
  *Ví dụ:* `Ông/Bà: Nguyễn Văn A - Chức danh: Tổng Giám đốc`
- [ ] **`[BLOCKER]` Số điện thoại / Hotline hỗ trợ khách hàng:**  
  *Biến môi trường:* `VITE_LEGAL_SUPPORT_PHONE`  
  *Ví dụ:* `024.1234.5678` hoặc `1900.xxxx`

---

## 2. THỦ TỤC VỚI CƠ QUAN QUẢN LÝ NHÀ NƯỚC (GOVERNMENT PROCEDURES)

### A. Đăng Ký Sàn Giao Dịch Thương Mại Điện Tử (Bộ Công Thương)
* **Căn cứ pháp lý:** Luật Thương mại điện tử số 122/2025/QH15 & Nghị định số 248/2026/NĐ-CP.
* **Cơ quan tiếp nhận:** Cục Thương mại điện tử và Kinh tế số - Bộ Công Thương.
* **Địa chỉ thực hiện:** Cổng thông tin Quản lý hoạt động TMĐT ([http://online.gov.vn](http://online.gov.vn)).
* **Checklist công việc:**
  - [ ] **`[HIGH]` Tạo tài khoản thương nhân** trên hệ thống `online.gov.vn` bằng Mã số thuế của doanh nghiệp.
  - [ ] **`[HIGH]` Nộp hồ sơ Đăng ký thiết lập website cung cấp dịch vụ Sàn giao dịch TMĐT**, bao gồm:
    1. Đơn đăng ký thiết lập website cung cấp dịch vụ TMĐT (theo mẫu);
    2. Bản sao Giấy chứng nhận đăng ký doanh nghiệp;
    3. Đề án cung cấp dịch vụ Sàn giao dịch TMĐT MentorX;
    4. Quy chế hoạt động Sàn giao dịch TMĐT (đã xây dựng tại [`/regulations`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/RegulationsPage.tsx));
    5. Mẫu hợp đồng dịch vụ / điều khoản sử dụng giữa sàn và người dùng (đã xây dựng tại [`/terms`](file:///d:/Mentor%20X/mentorx-fe/src/pages/legal/TermsPage.tsx)).
  - [ ] **`[HIGH]` Cập nhật Logo Bộ Công Thương sau khi được duyệt:**  
    Khi hồ sơ chuyển sang trạng thái "Đã duyệt", Cục TMĐT sẽ cấp mã xác thực và đường link kiểm tra dạng `http://online.gov.vn/Home/WebDetails/...`.  
    *Cập nhật vào `.env`:*
    ```env
    VITE_MOIT_STATUS=registered
    VITE_MOIT_VERIFICATION_URL=http://online.gov.vn/Home/WebDetails/xxxxx
    VITE_MOIT_REG_NUMBER=xxxxx/ĐK-TMĐT
    ```
    *(Hệ thống sẽ tự động hiển thị biểu tượng xác nhận chính thức trên footer).*

---

### B. Hồ Sơ Đánh Giá Tác Động Xử Lý Dữ Liệu Cá Nhân (DPIA - Bộ Công An)
* **Căn cứ pháp lý:** Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15 & Nghị định số 356/2025/NĐ-CP.
* **Cơ quan tiếp nhận:** Cục An ninh mạng và phòng, chống tội phạm sử dụng công nghệ cao (A05) - Bộ Công An.
* **Checklist công việc:**
  - [ ] **`[HIGH]` Lập Hồ sơ đánh giá tác động xử lý dữ liệu cá nhân (DPIA)** của MentorX (Căn cứ trên tài liệu [`DATA_INVENTORY.md`](file:///d:/Mentor%20X/DATA_INVENTORY.md)).
  - [ ] **`[HIGH]` Lập Hồ sơ đánh giá tác động chuyển dữ liệu cá nhân ra nước ngoài** đối với các luồng chuyển dữ liệu qua máy chủ Cloudinary, Supabase, Sentry, OpenRouter AI.
  - [ ] **`[HIGH]` Gửi 01 bộ hồ sơ chính thức tới Cục A05** trong vòng 60 ngày kể từ ngày bắt đầu hoạt động xử lý dữ liệu.
  - [ ] **`[MEDIUM]` Chỉ định chính thức Cán bộ / Bộ phận Bảo vệ Dữ liệu Cá nhân (DPO)** và công bố thông tin liên hệ.

---

## 3. THUẾ, KẾ TOÁN & VẬN HÀNH DỊCH VỤ

- [ ] **`[HIGH]` Xuất hóa đơn điện tử (E-Invoice) cho Phí dịch vụ nền tảng:**  
  Thiết lập quy trình xuất hóa đơn GTGT điện tử khi MentorX thu phí hoa hồng/phí dịch vụ kết nối từ các giao dịch thành công.
- [ ] **`[MEDIUM]` Cung cấp thông tin thuế định kỳ:**  
  Theo quy định về trách nhiệm của tổ chức quản lý sàn TMĐT, chuẩn bị dữ liệu định kỳ phục vụ việc cung cấp thông tin doanh thu của các cá nhân/mentor kinh doanh trên sàn cho cơ quan thuế khi có yêu cầu.
- [ ] **`[MEDIUM]` Cơ chế Header Unsubscribe cho Email Marketing:**  
  Khi tích hợp dịch vụ gửi email hàng loạt (SendGrid, AWS SES, Resend), đảm bảo cấu hình header `List-Unsubscribe` và liên kết hủy đăng ký một chạm (1-click unsubscribe) ở cuối mỗi email gửi đi theo Nghị định 91/2020/NĐ-CP.
- [ ] **`[MEDIUM]` Đăng ký Bảo hộ Nhãn hiệu & Sở hữu Trí tuệ:**  
  Nộp đơn đăng ký nhãn hiệu "MentorX" tại Cục Sở hữu Trí tuệ Việt Nam đối với nhóm ngành 35 (quảng cáo, tuyển dụng), 41 (giáo dục, đào tạo) và 42 (dịch vụ phần mềm, công nghệ).
