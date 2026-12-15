CREATE TABLE IF NOT EXISTS admins (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(80) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(30) NOT NULL DEFAULT 'ADMIN',
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_admins_username (username),
    UNIQUE KEY uk_admins_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    category_color VARCHAR(20) NOT NULL DEFAULT 'purple',
    event_date DATE NOT NULL,
    event_time VARCHAR(50) NOT NULL,
    venue VARCHAR(200) NOT NULL,
    map_link VARCHAR(500),
    fee DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    coordinator_name VARCHAR(120) NOT NULL,
    coordinator_phone VARCHAR(25) NOT NULL,
    is_open BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS students (
    id BIGINT NOT NULL AUTO_INCREMENT,
    register_no VARCHAR(40) NOT NULL,
    name VARCHAR(120) NOT NULL,
    department VARCHAR(100) NOT NULL,
    college VARCHAR(180),
    `year` VARCHAR(20) NOT NULL,
    email VARCHAR(150) NOT NULL,
    phone VARCHAR(25) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_students_register_no (register_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS registrations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    registration_code VARCHAR(40) NOT NULL,
    student_id BIGINT NOT NULL,
    total_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    source VARCHAR(20) NOT NULL DEFAULT 'WEBSITE',
    payment_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    payment_mode VARCHAR(20),
    utr_number VARCHAR(60),
    payment_screenshot_url VARCHAR(300),
    rejection_reason VARCHAR(255),
    razorpay_order_id VARCHAR(100),
    razorpay_payment_id VARCHAR(100),
    razorpay_signature VARCHAR(255),
    email_sent BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL,
    paid_at DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_registrations_code (registration_code),
    UNIQUE KEY uk_registrations_razorpay_order (razorpay_order_id),
    CONSTRAINT fk_registrations_student FOREIGN KEY (student_id) REFERENCES students (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS registration_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    registration_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    fee_snapshot DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_event (student_id, event_id),
    CONSTRAINT fk_reg_events_registration FOREIGN KEY (registration_id) REFERENCES registrations (id) ON DELETE CASCADE,
    CONSTRAINT fk_reg_events_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_reg_events_student FOREIGN KEY (student_id) REFERENCES students (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
