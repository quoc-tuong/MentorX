-- Coupon codes mentors can create to discount their courses/documents

CREATE TABLE coupons (
    id UUID PRIMARY KEY,
    instructor_id UUID NOT NULL REFERENCES users(id),
    code VARCHAR(50) NOT NULL UNIQUE,
    description TEXT,
    discount_type VARCHAR(20) NOT NULL,
    discount_percent NUMERIC(5,2),
    discount_amount_mxc NUMERIC(12,2),
    max_discount_amount_mxc NUMERIC(12,2),
    min_purchase_amount_mxc NUMERIC(12,2),
    applies_to_all_courses BOOLEAN NOT NULL DEFAULT FALSE,
    usage_limit_total INTEGER,
    usage_limit_per_user INTEGER NOT NULL DEFAULT 1,
    times_used INTEGER NOT NULL DEFAULT 0,
    starts_at TIMESTAMP,
    expires_at TIMESTAMP,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    deleted_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_coupons_instructor_id ON coupons(instructor_id);

-- Which courses/documents a coupon applies to (ignored when applies_to_all_courses = true)
CREATE TABLE coupon_courses (
    coupon_id UUID NOT NULL REFERENCES coupons(id),
    course_id UUID NOT NULL REFERENCES courses(id),
    PRIMARY KEY (coupon_id, course_id)
);

-- Redemption audit log, used to enforce per-user usage limits
CREATE TABLE coupon_redemptions (
    id UUID PRIMARY KEY,
    coupon_id UUID NOT NULL REFERENCES coupons(id),
    user_id UUID NOT NULL REFERENCES users(id),
    course_id UUID NOT NULL REFERENCES courses(id),
    enrollment_id UUID NOT NULL REFERENCES course_enrollments(id),
    discount_amount_mxc NUMERIC(12,2) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE INDEX idx_coupon_redemptions_coupon_user ON coupon_redemptions(coupon_id, user_id);
