CREATE TABLE sys_credential (
    user_id        VARCHAR(36)  NOT NULL,
    password_hash  VARCHAR(200) NOT NULL,
    must_change_yn CHAR(1)      NOT NULL,
    failed_count   INTEGER      NOT NULL,
    locked_until   ${ts},
    changed_at     ${ts}        NOT NULL,
    last_login_at  ${ts},
    CONSTRAINT pk_sys_credential PRIMARY KEY (user_id),
    CONSTRAINT fk_sys_credential_user FOREIGN KEY (user_id) REFERENCES cm_object (id) ON DELETE CASCADE
) ${opts};

CREATE TABLE sys_password_history (
    id            VARCHAR(36)  NOT NULL,
    user_id       VARCHAR(36)  NOT NULL,
    password_hash VARCHAR(200) NOT NULL,
    created_at    ${ts}        NOT NULL,
    CONSTRAINT pk_sys_password_history PRIMARY KEY (id),
    CONSTRAINT fk_sys_pwd_history_user FOREIGN KEY (user_id) REFERENCES cm_object (id) ON DELETE CASCADE
) ${opts};
CREATE INDEX ix_sys_pwd_history_user ON sys_password_history (user_id, created_at);

CREATE TABLE sys_login_session (
    id            VARCHAR(36) NOT NULL,
    user_id       VARCHAR(36) NOT NULL,
    current_hash  VARCHAR(64) NOT NULL,
    previous_hash VARCHAR(64),
    rotated_at    ${ts}       NOT NULL,
    created_at    ${ts}       NOT NULL,
    idle_until    ${ts}       NOT NULL,
    expires_at    ${ts}       NOT NULL,
    revoked_at    ${ts},
    client_ip     VARCHAR(45),
    user_agent    VARCHAR(300),
    CONSTRAINT pk_sys_login_session PRIMARY KEY (id),
    CONSTRAINT fk_sys_session_user FOREIGN KEY (user_id) REFERENCES cm_object (id) ON DELETE CASCADE
) ${opts};
CREATE INDEX ix_sys_session_user ON sys_login_session (user_id);
CREATE INDEX ix_sys_session_expires ON sys_login_session (expires_at);

CREATE TABLE sys_role_grant (
    role_id       VARCHAR(36)  NOT NULL,
    resource_name VARCHAR(100) NOT NULL,
    action_name   VARCHAR(20)  NOT NULL,
    CONSTRAINT pk_sys_role_grant PRIMARY KEY (role_id, resource_name, action_name),
    CONSTRAINT fk_sys_grant_role FOREIGN KEY (role_id) REFERENCES cm_object (id) ON DELETE CASCADE
) ${opts};

CREATE TABLE sys_audit_log (
    id          VARCHAR(36)  NOT NULL,
    occurred_at ${ts}        NOT NULL,
    event_type  VARCHAR(50)  NOT NULL,
    success_yn  CHAR(1)      NOT NULL,
    actor_id    VARCHAR(36),
    actor_name  VARCHAR(1000),
    client_ip   VARCHAR(45),
    target_type VARCHAR(50),
    target_id   VARCHAR(100),
    detail      VARCHAR(1000),
    CONSTRAINT pk_sys_audit_log PRIMARY KEY (id)
) ${opts};
CREATE INDEX ix_sys_audit_time ON sys_audit_log (occurred_at);

-- 여러 서버가 동시에 시작하거나 관리자 권한을 동시에 바꿀 때 순서를 정하는 행.
CREATE TABLE sys_lock (
    lock_name VARCHAR(50) NOT NULL,
    CONSTRAINT pk_sys_lock PRIMARY KEY (lock_name)
) ${opts};
INSERT INTO sys_lock (lock_name) VALUES ('SYSTEM');
