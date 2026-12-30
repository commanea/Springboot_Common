CREATE TABLE sys_two_factor (
    user_id       VARCHAR(36)  NOT NULL,
    secret_cipher VARCHAR(300) NOT NULL,
    confirmed_yn  CHAR(1)      NOT NULL,
    last_step     INTEGER      NOT NULL,
    created_at    ${ts}        NOT NULL,
    CONSTRAINT pk_sys_two_factor PRIMARY KEY (user_id),
    CONSTRAINT fk_sys_two_factor_user FOREIGN KEY (user_id) REFERENCES cm_object (id) ON DELETE CASCADE
) ${opts};

CREATE TABLE sys_recovery_code (
    user_id   VARCHAR(36) NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    CONSTRAINT pk_sys_recovery_code PRIMARY KEY (user_id, code_hash),
    CONSTRAINT fk_sys_recovery_user FOREIGN KEY (user_id) REFERENCES cm_object (id) ON DELETE CASCADE
) ${opts};

CREATE TABLE sys_one_time_token (
    token_hash VARCHAR(64) NOT NULL,
    user_id    VARCHAR(36) NOT NULL,
    purpose    VARCHAR(20) NOT NULL,
    created_at ${ts}       NOT NULL,
    expires_at ${ts}       NOT NULL,
    CONSTRAINT pk_sys_one_time_token PRIMARY KEY (token_hash),
    CONSTRAINT fk_sys_token_user FOREIGN KEY (user_id) REFERENCES cm_object (id) ON DELETE CASCADE
) ${opts};
CREATE INDEX ix_sys_token_user ON sys_one_time_token (user_id, purpose);
CREATE INDEX ix_sys_token_expires ON sys_one_time_token (expires_at);
