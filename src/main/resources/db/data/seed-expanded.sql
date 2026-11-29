-- Insert platform settings (expanded)
INSERT INTO platform_settings (key, value, description, updated_at) VALUES
('platform_fee_percent', '10.00', 'Platform commission % deducted from each job payment', CURRENT_TIMESTAMP),
('withdrawal_fee_percent', '2.00', 'Fee % charged on each withdrawal', CURRENT_TIMESTAMP),
('min_withdrawal_mxc', '100.00', 'Minimum MXC amount to request withdrawal', CURRENT_TIMESTAMP),
('max_withdrawal_mxc_per_day', '10000.00', 'Maximum MXC withdrawable per day per user', CURRENT_TIMESTAMP),
('auto_approve_withdrawal_mxc', '500.00', 'Withdrawals below this amount auto-approve', CURRENT_TIMESTAMP),
('mxc_to_vnd_rate', '1000.00', 'Conversion: 1 MXC = X VND', CURRENT_TIMESTAMP),
('mxc_to_usd_rate', '0.04', 'Conversion: 1 MXC = X USD', CURRENT_TIMESTAMP),
('new_user_bonus_mxc', '50.00', 'MXC gifted to new users on first email verification', CURRENT_TIMESTAMP),
('max_proposals_per_job', '20', 'Max proposals a job can receive', CURRENT_TIMESTAMP),
('mentor_badges.show_approved', 'true', 'Show approved badge', CURRENT_TIMESTAMP),
('mentor_badges.show_featured', 'true', 'Show featured badge', CURRENT_TIMESTAMP),
('mentor_badges.show_top_rated', 'true', 'Show top rated badge', CURRENT_TIMESTAMP),
('mentor_badges.show_fast_response', 'true', 'Show fast response badge', CURRENT_TIMESTAMP),
('mentor_badges.show_experience', 'true', 'Show experience badge', CURRENT_TIMESTAMP),
('mentor_badges.show_direct_booking', 'true', 'Show direct booking badge', CURRENT_TIMESTAMP),
('mentor_badges.show_public_proof', 'true', 'Show public proof badge', CURRENT_TIMESTAMP),
('mentor_badges.show_multilingual', 'true', 'Show multilingual badge', CURRENT_TIMESTAMP),
('mentor_badges.top_rated_min_rating', '4.8', 'Minimum rating for top rated badge', CURRENT_TIMESTAMP),
('mentor_badges.top_rated_min_reviews', '10', 'Minimum reviews for top rated badge', CURRENT_TIMESTAMP),
('mentor_badges.fast_response_max_hours', '4', 'Max response time hours for fast response badge', CURRENT_TIMESTAMP),
('mentor_badges.experience_min_years', '5', 'Min years of experience for badge', CURRENT_TIMESTAMP),
('mentor_badges.multilingual_min_languages', '2', 'Min languages for multilingual badge', CURRENT_TIMESTAMP),
('mentor_badges.profile_max_badges', '5', 'Max badges on mentor profile', CURRENT_TIMESTAMP),
('mentor_badges.list_max_badges', '3', 'Max badges on list view', CURRENT_TIMESTAMP)
ON CONFLICT (key) DO NOTHING;

-- Insert comprehensive categories
INSERT INTO categories (slug, label_vi, label_en, label_zh, label_ja, display_order, is_active, created_at) VALUES
('software-dev', 'Lập trình & CNTT', 'Software Development & IT', '软件开发与IT', 'ソフトウェア開発とIT', 1, TRUE, CURRENT_TIMESTAMP),
('data-ai', 'Dữ liệu & Trí tuệ nhân tạo', 'Data & AI', '数据与AI', 'データ＆AI', 2, TRUE, CURRENT_TIMESTAMP),
('design-creative', 'Thiết kế & Sáng tạo', 'Design & Creative', '设计与创意', 'デザインとクリエイティブ', 3, TRUE, CURRENT_TIMESTAMP),
('business-management', 'Kinh doanh & Quản lý', 'Business & Management', '商业与管理', 'ビジネス＆マネジメント', 4, TRUE, CURRENT_TIMESTAMP),
('finance-accounting', 'Tài chính & Kế toán', 'Finance & Accounting', '财务与会计', '財務と会計', 5, TRUE, CURRENT_TIMESTAMP),
('marketing-sales', 'Marketing & Bán hàng', 'Marketing & Sales', '营销与销售', 'マーケティング＆セールス', 6, TRUE, CURRENT_TIMESTAMP),
('languages', 'Ngoại ngữ', 'Languages', '语言', '言語', 7, TRUE, CURRENT_TIMESTAMP),
('personal-dev', 'Phát triển bản thân', 'Personal Development', '个人发展', '自己開発', 8, TRUE, CURRENT_TIMESTAMP),
('engineering', 'Kỹ thuật cơ bản', 'Engineering', '工程', 'エンジニアリング', 9, TRUE, CURRENT_TIMESTAMP),
('healthcare', 'Y tế & Sức khỏe', 'Healthcare & Wellness', '医疗保健与健康', 'ヘルスケアとウェルネス', 10, TRUE, CURRENT_TIMESTAMP),
('education-training', 'Giáo dục & Đào tạo', 'Education & Training', '教育与培训', '教育とトレーニング', 11, TRUE, CURRENT_TIMESTAMP),
('law-legal', 'Pháp lý', 'Law & Legal', '法律', '法律', 12, TRUE, CURRENT_TIMESTAMP)
ON CONFLICT (slug) DO NOTHING;

-- Insert comprehensive skills
INSERT INTO skills (slug, label_vi, label_en, label_zh, label_ja, is_active, created_at) VALUES
-- Software & IT
('java', 'Java', 'Java', 'Java', 'Java', TRUE, CURRENT_TIMESTAMP),
('python', 'Python', 'Python', 'Python', 'Python', TRUE, CURRENT_TIMESTAMP),
('javascript', 'JavaScript', 'JavaScript', 'JavaScript', 'JavaScript', TRUE, CURRENT_TIMESTAMP),
('typescript', 'TypeScript', 'TypeScript', 'TypeScript', 'TypeScript', TRUE, CURRENT_TIMESTAMP),
('csharp', 'C# / .NET', 'C# / .NET', 'C# / .NET', 'C# / .NET', TRUE, CURRENT_TIMESTAMP),
('cpp', 'C++', 'C++', 'C++', 'C++', TRUE, CURRENT_TIMESTAMP),
('php', 'PHP', 'PHP', 'PHP', 'PHP', TRUE, CURRENT_TIMESTAMP),
('ruby', 'Ruby on Rails', 'Ruby on Rails', 'Ruby on Rails', 'Ruby on Rails', TRUE, CURRENT_TIMESTAMP),
('go', 'Go (Golang)', 'Go (Golang)', 'Go (Golang)', 'Go (Golang)', TRUE, CURRENT_TIMESTAMP),
('swift', 'Swift / iOS', 'Swift / iOS', 'Swift / iOS', 'Swift / iOS', TRUE, CURRENT_TIMESTAMP),
('kotlin', 'Kotlin / Android', 'Kotlin / Android', 'Kotlin / Android', 'Kotlin / Android', TRUE, CURRENT_TIMESTAMP),
('flutter', 'Flutter', 'Flutter', 'Flutter', 'Flutter', TRUE, CURRENT_TIMESTAMP),
('react', 'React.js', 'React.js', 'React.js', 'React.js', TRUE, CURRENT_TIMESTAMP),
('angular', 'Angular', 'Angular', 'Angular', 'Angular', TRUE, CURRENT_TIMESTAMP),
('vue', 'Vue.js', 'Vue.js', 'Vue.js', 'Vue.js', TRUE, CURRENT_TIMESTAMP),
('nodejs', 'Node.js', 'Node.js', 'Node.js', 'Node.js', TRUE, CURRENT_TIMESTAMP),
('spring-boot', 'Spring Boot', 'Spring Boot', 'Spring Boot', 'Spring Boot', TRUE, CURRENT_TIMESTAMP),
('aws', 'AWS (Amazon Web Services)', 'AWS', 'AWS', 'AWS', TRUE, CURRENT_TIMESTAMP),
('azure', 'Microsoft Azure', 'Microsoft Azure', 'Microsoft Azure', 'Microsoft Azure', TRUE, CURRENT_TIMESTAMP),
('gcp', 'Google Cloud (GCP)', 'Google Cloud', 'Google Cloud', 'Google Cloud', TRUE, CURRENT_TIMESTAMP),
('docker', 'Docker', 'Docker', 'Docker', 'Docker', TRUE, CURRENT_TIMESTAMP),
('kubernetes', 'Kubernetes', 'Kubernetes', 'Kubernetes', 'Kubernetes', TRUE, CURRENT_TIMESTAMP),
('devops', 'DevOps', 'DevOps', 'DevOps', 'DevOps', TRUE, CURRENT_TIMESTAMP),
('blockchain', 'Blockchain / Web3', 'Blockchain / Web3', 'Blockchain / Web3', 'Blockchain / Web3', TRUE, CURRENT_TIMESTAMP),
('cybersecurity', 'Bảo mật / Cybersecurity', 'Cybersecurity', '网络安全', 'サイバーセキュリティ', TRUE, CURRENT_TIMESTAMP),

-- Data & AI
('machine-learning', 'Machine Learning', 'Machine Learning', '机器学习', '機械学習', TRUE, CURRENT_TIMESTAMP),
('deep-learning', 'Deep Learning', 'Deep Learning', '深度学习', 'ディープラーニング', TRUE, CURRENT_TIMESTAMP),
('nlp', 'Xử lý ngôn ngữ tự nhiên (NLP)', 'Natural Language Processing', '自然语言处理', '自然言語処理', TRUE, CURRENT_TIMESTAMP),
('data-science', 'Khoa học dữ liệu (Data Science)', 'Data Science', '数据科学', 'データサイエンス', TRUE, CURRENT_TIMESTAMP),
('data-analysis', 'Phân tích dữ liệu', 'Data Analysis', '数据分析', 'データ分析', TRUE, CURRENT_TIMESTAMP),
('data-engineering', 'Kỹ sư dữ liệu', 'Data Engineering', '数据工程', 'データエンジニアリング', TRUE, CURRENT_TIMESTAMP),
('sql', 'SQL', 'SQL', 'SQL', 'SQL', TRUE, CURRENT_TIMESTAMP),
('power-bi', 'Power BI', 'Power BI', 'Power BI', 'Power BI', TRUE, CURRENT_TIMESTAMP),
('tableau', 'Tableau', 'Tableau', 'Tableau', 'Tableau', TRUE, CURRENT_TIMESTAMP),

-- Design & Creative
('ui-ux', 'Thiết kế UI/UX', 'UI/UX Design', 'UI/UX设计', 'UI/UXデザイン', TRUE, CURRENT_TIMESTAMP),
('graphic-design', 'Thiết kế đồ họa', 'Graphic Design', '平面设计', 'グラフィックデザイン', TRUE, CURRENT_TIMESTAMP),
('figma', 'Figma', 'Figma', 'Figma', 'Figma', TRUE, CURRENT_TIMESTAMP),
('adobe-photoshop', 'Adobe Photoshop', 'Adobe Photoshop', 'Adobe Photoshop', 'Adobe Photoshop', TRUE, CURRENT_TIMESTAMP),
('adobe-illustrator', 'Adobe Illustrator', 'Adobe Illustrator', 'Adobe Illustrator', 'Adobe Illustrator', TRUE, CURRENT_TIMESTAMP),
('video-editing', 'Chỉnh sửa video', 'Video Editing', '视频编辑', 'ビデオ編集', TRUE, CURRENT_TIMESTAMP),
('animation', 'Hoạt hình (Animation)', 'Animation', '动画', 'アニメーション', TRUE, CURRENT_TIMESTAMP),
('3d-modeling', 'Thiết kế 3D', '3D Modeling', '3D建模', '3Dモデリング', TRUE, CURRENT_TIMESTAMP),

-- Business & Management
('product-management', 'Quản lý sản phẩm (PM)', 'Product Management', '产品管理', 'プロダクトマネジメント', TRUE, CURRENT_TIMESTAMP),
('project-management', 'Quản lý dự án', 'Project Management', '项目管理', 'プロジェクト管理', TRUE, CURRENT_TIMESTAMP),
('agile-scrum', 'Agile / Scrum', 'Agile / Scrum', 'Agile / Scrum', 'Agile / Scrum', TRUE, CURRENT_TIMESTAMP),
('business-analysis', 'Phân tích nghiệp vụ (BA)', 'Business Analysis', '业务分析', 'ビジネスアナリシス', TRUE, CURRENT_TIMESTAMP),
('leadership', 'Kỹ năng lãnh đạo', 'Leadership', '领导力', 'リーダーシップ', TRUE, CURRENT_TIMESTAMP),
('startup', 'Khởi nghiệp (Startup)', 'Startup', '创业', 'スタートアップ', TRUE, CURRENT_TIMESTAMP),

-- Finance & Accounting
('corporate-finance', 'Tài chính doanh nghiệp', 'Corporate Finance', '企业融资', '企業財務', TRUE, CURRENT_TIMESTAMP),
('accounting', 'Kế toán', 'Accounting', '会计', '会計', TRUE, CURRENT_TIMESTAMP),
('investment', 'Đầu tư (Investment)', 'Investment', '投资', '投資', TRUE, CURRENT_TIMESTAMP),
('crypto-trading', 'Giao dịch tiền mã hóa', 'Crypto Trading', '加密货币交易', '仮想通貨取引', TRUE, CURRENT_TIMESTAMP),
('financial-modeling', 'Mô hình tài chính', 'Financial Modeling', '财务建模', '財務モデリング', TRUE, CURRENT_TIMESTAMP),

-- Marketing & Sales
('digital-marketing', 'Digital Marketing', 'Digital Marketing', '数字营销', 'デジタルマーケティング', TRUE, CURRENT_TIMESTAMP),
('seo', 'SEO', 'SEO', 'SEO', 'SEO', TRUE, CURRENT_TIMESTAMP),
('content-marketing', 'Content Marketing', 'Content Marketing', '内容营销', 'コンテンツマーケティング', TRUE, CURRENT_TIMESTAMP),
('social-media', 'Social Media', 'Social Media', '社交媒体', 'ソーシャルメディア', TRUE, CURRENT_TIMESTAMP),
('b2b-sales', 'Bán hàng B2B', 'B2B Sales', 'B2B销售', 'B2Bセールス', TRUE, CURRENT_TIMESTAMP),
('sales-strategy', 'Chiến lược bán hàng', 'Sales Strategy', '销售策略', '販売戦略', TRUE, CURRENT_TIMESTAMP),

-- Languages
('english-communication', 'Giao tiếp tiếng Anh', 'English Communication', '英语交流', '英語コミュニケーション', TRUE, CURRENT_TIMESTAMP),
('ielts-prep', 'Luyện thi IELTS', 'IELTS Preparation', '雅思备考', 'IELTS準備', TRUE, CURRENT_TIMESTAMP),
('japanese', 'Tiếng Nhật', 'Japanese', '日语', '日本語', TRUE, CURRENT_TIMESTAMP),
('chinese', 'Tiếng Trung', 'Chinese', '中文', '中国語', TRUE, CURRENT_TIMESTAMP),

-- Personal Development
('career-coaching', 'Tư vấn nghề nghiệp', 'Career Coaching', '职业辅导', 'キャリアコーチング', TRUE, CURRENT_TIMESTAMP),
('public-speaking', 'Kỹ năng thuyết trình', 'Public Speaking', '公开演讲', 'パブリックスピーキング', TRUE, CURRENT_TIMESTAMP),
('time-management', 'Quản lý thời gian', 'Time Management', '时间管理', '時間管理', TRUE, CURRENT_TIMESTAMP),
('interview-prep', 'Luyện phỏng vấn', 'Interview Preparation', '面试准备', '面接対策', TRUE, CURRENT_TIMESTAMP),

-- Healthcare & Law
('medical-research', 'Nghiên cứu y khoa', 'Medical Research', '医学研究', '医学研究', TRUE, CURRENT_TIMESTAMP),
('corporate-law', 'Luật doanh nghiệp', 'Corporate Law', '公司法', '企業法', TRUE, CURRENT_TIMESTAMP),
('intellectual-property', 'Sở hữu trí tuệ', 'Intellectual Property', '知识产权', '知的財産権', TRUE, CURRENT_TIMESTAMP)
ON CONFLICT (slug) DO NOTHING;
