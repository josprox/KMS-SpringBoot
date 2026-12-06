ALTER TABLE admin_users ADD COLUMN display_name VARCHAR(120) NOT NULL DEFAULT '';
ALTER TABLE admin_users ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE admin_users ADD COLUMN created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6);

UPDATE admin_users SET display_name = username WHERE display_name = '';

CREATE TABLE api_credentials (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    token_id VARCHAR(24) UNIQUE NOT NULL,
    token_hash CHAR(64) NOT NULL,
    label VARCHAR(120) NOT NULL,
    user_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    last_used_at DATETIME(6) NULL,
    CONSTRAINT fk_api_credentials_user FOREIGN KEY (user_id) REFERENCES admin_users(id) ON DELETE CASCADE
);

CREATE INDEX idx_api_credentials_user ON api_credentials(user_id);
