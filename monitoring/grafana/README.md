# Grafana Alerting & Observability Guide - Backend MentorX

Tài liệu hướng dẫn cấu hình, bảo trì và kiểm thử hệ thống Alerting Grafana / Loki cho Backend MentorX.

---

## 1. Kiến Trúc & Nhãn Log (Log Labels)

Trong dự án `mentorx-be`, Logback được cấu hình qua [`logback-spring.xml`](file:///d:/Mentor%20X/mentorx-be/src/main/resources/logback-spring.xml) đẩy trực tiếp log lên Grafana Cloud Loki:

* **Loki Endpoint:** `${LOKI_URL}` (ví dụ: `https://logs-prod-020.grafana.net/loki/api/v1/push`)
* **Service Name (App):** `mentorx-api` (theo `spring.application.name` trong [`application.yml`](file:///d:/Mentor%20X/mentorx-be/src/main/resources/application.yml))
* **Nhãn đẩy vào Loki (`<label>` pattern):**
  * `app=mentorx-api` (hoặc `mentorx-be`)
  * `level=ERROR` / `WARN` / `INFO`
  * `host=${HOSTNAME}`

---

## 2. Nguyên Nhân Gốc (Root Cause) Của Lỗi `DatasourceNoData`

Khi Telegram nhận alert:
* `alertname = DatasourceNoData`
* `Value: [no value]`
* `datasource_uid = grafanacloud-usage-insights`
* `rulename = Cảnh báo lỗi Backend MentorX`

Có **2 nguyên nhân cốt lõi**:
1. **Sai Datasource UID (`grafanacloud-usage-insights`):**
   * `grafanacloud-usage-insights` là datasource nội bộ dạng Prometheus của Grafana Cloud dùng để đo lường dung lượng/billing, không chứa log ứng dụng Loki.
   * Cần đổi datasource sang **Loki** (UID thường là `grafanacloud-logs` hoặc UID datasource Loki của stack).
2. **Cơ chế xử lý `No Data` của Grafana Alerting:**
   * Khi backend chạy bình thường và **hoàn toàn KHÔNG có log ERROR**, LogQL query `{app="mentorx-api", level="ERROR"}` trả về `[]` (empty series).
   * Mặc định Grafana Alert Rule coi kết quả trống là `No Data` và cấu hình mặc định là `Alerting`. Grafana tự động sinh ra một alert mang tên `DatasourceNoData` kèm annotation của rule, khiến Telegram nhận cảnh báo sai rằng "backend có ERROR" dù hệ thống hoàn toàn bình thường.

---

## 3. Cấu Trình Alert Rule Chuẩn (Đã Khắc Phục)

### A. Pipeline Query & Expressions
* **Query A (Loki Datasource):**
  ```logql
  sum(count_over_time({app=~"mentorx-api|mentorx-be", level=~"(?i)ERROR"}[5m]))
  ```
  *(Đếm tổng số log ERROR xuất hiện trong cửa sổ trượt 5 phút)*
* **Expression B (Reduce):**
  * **Input:** `A`
  * **Function:** `Last` (hoặc `Sum`)
  * **Mode:** `Drop non-numeric`
* **Expression C (Math / Threshold):**
  * **Expression:** `$B > 0`
  * **Threshold Condition:** `Is Above 0`

### B. Xử lý No Data & Error
* **Alert state if no data or all values are null (`no_data_state`):** **`OK`** (hoặc `Normal`).
  * *Khi không có ERROR -> No Data -> Trạng thái đánh giá là Normal/OK (Không phát chuông).*
* **Alert state if execution error or timeout (`exec_err_state`):** **`Error`** (hoặc `Alerting`).
  * *Khi Loki thực sự sập hoặc lỗi kết nối -> Báo lỗi Datasource Error riêng biệt.*

---

## 4. Các File Cấu Hình

* [`mentorx-backend-error-alert.json`](file:///d:/Mentor%20X/mentorx-be/monitoring/grafana/alerts/mentorx-backend-error-alert.json): File JSON chuẩn Grafana Alert Rule để Import vào Grafana Cloud Alerting.
* [`alert-rules-provisioning.yaml`](file:///d:/Mentor%20X/mentorx-be/monitoring/grafana/alerts/alert-rules-provisioning.yaml): File YAML provisioning nếu triển khai tự động qua Grafana Provisioning / Terraform.
* [`telegram-template.tmpl`](file:///d:/Mentor%20X/mentorx-be/monitoring/grafana/alerts/telegram-template.tmpl): Mẫu tin nhắn Telegram Contact Point hiển thị rõ số lượng lỗi, service, host và link.

---

## 5. Kịch Bản Kiểm Thử (Verification Cases)

| Kịch Bản | Kỳ Vọng | Kết Quả Đánh Giá |
| :--- | :--- | :--- |
| **1. Bình thường (0 log ERROR)** | Query A trả về empty/0. Grafana đánh giá `NoData -> OK`. | **Normal (Không bắn alert)** |
| **2. Phát sinh ERROR thực tế** | Có ít nhất 1 log ERROR trong 5m (`$B > 0`). | **Firing (Bắn Telegram alert kèm số lượng lỗi và service)** |
| **3. Loki sập / Sai Datasource** | Query timeout hoặc datasource không phản hồi. | **Execution Error (Báo lỗi hạ tầng/Loki, không nhầm lẫn với lỗi backend)** |
