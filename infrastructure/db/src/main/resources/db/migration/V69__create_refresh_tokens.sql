CREATE TABLE refresh_tokens (
    refresh_token_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT NOT NULL,
    client VARCHAR(10) NOT NULL,                -- 받은 로그인. APP / ADMIN
    token_hash CHAR(64) NOT NULL,               -- 원문의 SHA-256 hex. 원문은 저장하지 않는다
    expires_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 재발급·로그아웃 때 토큰으로 행을 찾는다
CREATE UNIQUE INDEX uk_refresh_tokens_token_hash ON refresh_tokens (token_hash);

-- 탈퇴 때 회원의 토큰을 모두 지운다
CREATE INDEX idx_refresh_tokens_member_id ON refresh_tokens (member_id);

-- 공용 비밀번호를 바꿀 때 운영진 로그인 토큰을 모두 지운다
CREATE INDEX idx_refresh_tokens_client ON refresh_tokens (client);

-- 만료된 행을 정리한다
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens (expires_at);
