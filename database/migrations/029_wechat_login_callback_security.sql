-- 补齐微信扫码登录回调、客户端来源和协议同意快照的安全字段。
USE dongclaw;

ALTER TABLE wechat_login_sessions
    ADD COLUMN client_ip_hash CHAR(64) NOT NULL COMMENT '创建二维码的客户端 IP 摘要'
        AFTER state_hash,
    ADD COLUMN oauth_code_hash CHAR(64) NULL COMMENT '一次性授权码摘要' AFTER client_ip_hash,
    ADD COLUMN version BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '乐观锁版本'
        AFTER delivered_at,
    ADD KEY idx_wechat_login_sessions_user_status (user_id, status, created_at);

CREATE TABLE wechat_login_session_agreements (
    session_id BIGINT UNSIGNED NOT NULL COMMENT '扫码登录会话',
    document_key VARCHAR(64) NOT NULL COMMENT '同意的协议文档键',
    document_version VARCHAR(64) NOT NULL COMMENT '同意的协议版本',
    PRIMARY KEY (session_id, document_key),
    CONSTRAINT fk_wechat_login_agreements_session
        FOREIGN KEY (session_id) REFERENCES wechat_login_sessions (id) ON DELETE CASCADE
) ENGINE=InnoDB COMMENT='微信扫码登录时用户确认的协议版本快照';
