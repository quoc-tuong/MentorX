-- V2.40.0: Create Legal Documents and User Consent Logs tables
-- Vietnam Law 91/2025/QH15 & Law 122/2025/QH15 Compliance

CREATE TABLE IF NOT EXISTS legal_documents (
    id SERIAL PRIMARY KEY,
    doc_type VARCHAR(50) NOT NULL,
    version VARCHAR(20) NOT NULL,
    content_vi TEXT,
    content_en TEXT,
    content_zh TEXT,
    content_ja TEXT,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_legal_docs_type_current ON legal_documents(doc_type, is_current);

CREATE TABLE IF NOT EXISTS user_consent_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    doc_type VARCHAR(50) NOT NULL,
    version VARCHAR(20) NOT NULL,
    consented_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ip_address VARCHAR(45)
);

CREATE INDEX IF NOT EXISTS idx_consent_logs_user_doc ON user_consent_logs(user_id, doc_type);
CREATE INDEX IF NOT EXISTS idx_consent_logs_consented_at ON user_consent_logs(consented_at);

-- Seed initial legal document versions
INSERT INTO legal_documents (doc_type, version, is_current, published_at, content_vi, content_en)
VALUES 
('TERMS', '2.4.0', TRUE, CURRENT_TIMESTAMP, 'Điều khoản sử dụng dịch vụ MentorX theo Luật Thương mại điện tử 122/2025/QH15', 'MentorX Terms of Service 2026'),
('PRIVACY', '2.4.0', TRUE, CURRENT_TIMESTAMP, 'Chính sách bảo vệ dữ liệu cá nhân theo Luật 91/2025/QH15', 'MentorX Personal Data Protection Policy 2026'),
('REGULATIONS', '2.4.0', TRUE, CURRENT_TIMESTAMP, 'Quy chế hoạt động Sàn giao dịch TMĐT MentorX theo Nghị định 248/2026/NĐ-CP', 'MentorX Platform Operating Regulations 2026'),
('COOKIES', '2.4.0', TRUE, CURRENT_TIMESTAMP, 'Chính sách Cookie và công nghệ theo dõi', 'MentorX Cookie Policy 2026'),
('PAYMENT_ESCROW', '2.4.0', TRUE, CURRENT_TIMESTAMP, 'Chính sách thanh toán, ký quỹ Escrow và hoàn tiền', 'MentorX Payment and Escrow Policy 2026'),
('COMPLAINT_PROCEDURE', '2.4.0', TRUE, CURRENT_TIMESTAMP, 'Quy trình tiếp nhận và giải quyết khiếu nại, tranh chấp theo Luật 19/2023/QH15', 'MentorX Complaint and Dispute Resolution Procedure 2026')
ON CONFLICT DO NOTHING;
