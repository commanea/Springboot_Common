-- 모든 지원 DB에서 실행된다. DB마다 다른 자료형은 application-<DB>.yml의 placeholders로 바꾼다.

CREATE TABLE cm_class (
    id          VARCHAR(36)  NOT NULL,
    code        VARCHAR(50)  NOT NULL,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    icon        VARCHAR(50),
    parent_id   VARCHAR(36),
    abstract_yn CHAR(1)      NOT NULL,
    system_yn   CHAR(1)      NOT NULL,
    sort_order  INTEGER      NOT NULL,
    version     INTEGER      NOT NULL,
    created_at  ${ts}        NOT NULL,
    created_by  VARCHAR(36),
    updated_at  ${ts}        NOT NULL,
    updated_by  VARCHAR(36),
    CONSTRAINT pk_cm_class PRIMARY KEY (id),
    CONSTRAINT uk_cm_class_code UNIQUE (code),
    CONSTRAINT fk_cm_class_parent FOREIGN KEY (parent_id) REFERENCES cm_class (id)
) ${opts};

CREATE TABLE cm_attribute (
    id           VARCHAR(36)  NOT NULL,
    code         VARCHAR(50)  NOT NULL,
    name         VARCHAR(100) NOT NULL,
    description  VARCHAR(500),
    data_type    VARCHAR(20)  NOT NULL,
    ref_class_id VARCHAR(36),
    code_group   VARCHAR(50),
    max_length   INTEGER,
    min_value    NUMERIC(20, 5),
    max_value    NUMERIC(20, 5),
    pattern      VARCHAR(200),
    system_yn    CHAR(1)      NOT NULL,
    version      INTEGER      NOT NULL,
    created_at   ${ts}        NOT NULL,
    created_by   VARCHAR(36),
    updated_at   ${ts}        NOT NULL,
    updated_by   VARCHAR(36),
    CONSTRAINT pk_cm_attribute PRIMARY KEY (id),
    CONSTRAINT uk_cm_attribute_code UNIQUE (code),
    CONSTRAINT fk_cm_attribute_class FOREIGN KEY (ref_class_id) REFERENCES cm_class (id)
) ${opts};

CREATE TABLE cm_class_field (
    id            VARCHAR(36)  NOT NULL,
    class_id      VARCHAR(36)  NOT NULL,
    attribute_id  VARCHAR(36)  NOT NULL,
    code          VARCHAR(50)  NOT NULL,
    name          VARCHAR(100) NOT NULL,
    title_yn      CHAR(1)      NOT NULL,
    required_yn   CHAR(1)      NOT NULL,
    unique_yn     CHAR(1)      NOT NULL,
    multiple_yn   CHAR(1)      NOT NULL,
    searchable_yn CHAR(1)      NOT NULL,
    listed_yn     CHAR(1)      NOT NULL,
    system_yn     CHAR(1)      NOT NULL,
    sort_order    INTEGER      NOT NULL,
    CONSTRAINT pk_cm_class_field PRIMARY KEY (id),
    CONSTRAINT uk_cm_class_field_code UNIQUE (class_id, code),
    CONSTRAINT fk_cm_class_field_class FOREIGN KEY (class_id) REFERENCES cm_class (id),
    CONSTRAINT fk_cm_class_field_attr FOREIGN KEY (attribute_id) REFERENCES cm_attribute (id)
) ${opts};

CREATE TABLE cm_object (
    id         VARCHAR(36)   NOT NULL,
    class_id   VARCHAR(36)   NOT NULL,
    name       VARCHAR(1000) NOT NULL,
    version    INTEGER       NOT NULL,
    created_at ${ts}         NOT NULL,
    created_by VARCHAR(36),
    updated_at ${ts}         NOT NULL,
    updated_by VARCHAR(36),
    CONSTRAINT pk_cm_object PRIMARY KEY (id),
    CONSTRAINT fk_cm_object_class FOREIGN KEY (class_id) REFERENCES cm_class (id)
) ${opts};
CREATE INDEX ix_cm_object_class ON cm_object (class_id, updated_at);

CREATE TABLE cm_file (
    id            VARCHAR(36)  NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    content_type  VARCHAR(100) NOT NULL,
    byte_size     NUMERIC(19)  NOT NULL,
    sha256        VARCHAR(64)  NOT NULL,
    storage_key   VARCHAR(200) NOT NULL,
    object_id     VARCHAR(36),
    created_at    ${ts}        NOT NULL,
    created_by    VARCHAR(36)  NOT NULL,
    CONSTRAINT pk_cm_file PRIMARY KEY (id)
) ${opts};
CREATE INDEX ix_cm_file_object ON cm_file (object_id, created_at);

CREATE TABLE cm_object_value (
    object_id     VARCHAR(36) NOT NULL,
    field_id      VARCHAR(36) NOT NULL,
    seq           INTEGER     NOT NULL,
    text_value    VARCHAR(1000),
    long_value    ${clob},
    number_value  NUMERIC(20, 5),
    time_value    ${ts},
    ref_object_id VARCHAR(36),
    file_id       VARCHAR(36),
    CONSTRAINT pk_cm_object_value PRIMARY KEY (object_id, field_id, seq),
    CONSTRAINT fk_cm_value_object FOREIGN KEY (object_id) REFERENCES cm_object (id),
    CONSTRAINT fk_cm_value_field FOREIGN KEY (field_id) REFERENCES cm_class_field (id),
    CONSTRAINT fk_cm_value_ref FOREIGN KEY (ref_object_id) REFERENCES cm_object (id),
    CONSTRAINT fk_cm_value_file FOREIGN KEY (file_id) REFERENCES cm_file (id)
) ${opts};
CREATE INDEX ix_cm_value_number ON cm_object_value (field_id, number_value);
CREATE INDEX ix_cm_value_time ON cm_object_value (field_id, time_value);
CREATE INDEX ix_cm_value_ref ON cm_object_value (ref_object_id, field_id);
CREATE INDEX ix_cm_value_file ON cm_object_value (file_id);

-- 중복 금지 항목의 값. 동시에 저장해도 기본 키가 중복을 막는다.
CREATE TABLE cm_unique_value (
    field_id   VARCHAR(36) NOT NULL,
    value_hash VARCHAR(64) NOT NULL,
    object_id  VARCHAR(36) NOT NULL,
    CONSTRAINT pk_cm_unique_value PRIMARY KEY (field_id, value_hash),
    CONSTRAINT fk_cm_unique_field FOREIGN KEY (field_id) REFERENCES cm_class_field (id),
    CONSTRAINT fk_cm_unique_object FOREIGN KEY (object_id) REFERENCES cm_object (id)
) ${opts};
CREATE INDEX ix_cm_unique_object ON cm_unique_value (object_id);

-- 객체가 삭제된 뒤에도 남아야 하므로 외래 키를 두지 않는다.
CREATE TABLE cm_object_history (
    id              VARCHAR(36)   NOT NULL,
    object_id       VARCHAR(36)   NOT NULL,
    class_code      VARCHAR(50)   NOT NULL,
    object_name     VARCHAR(1000) NOT NULL,
    action_type     VARCHAR(20)   NOT NULL,
    object_version  INTEGER       NOT NULL,
    snapshot        ${clob}       NOT NULL,
    changed_at      ${ts}         NOT NULL,
    changed_by      VARCHAR(36),
    changed_by_name VARCHAR(1000),
    CONSTRAINT pk_cm_object_history PRIMARY KEY (id)
) ${opts};
CREATE INDEX ix_cm_history_object ON cm_object_history (object_id, changed_at);
