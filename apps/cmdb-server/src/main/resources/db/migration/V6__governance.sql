-- 개인정보처럼 누가 봤는지 남겨야 하는 클래스.
ALTER TABLE cm_class ADD read_audited_yn CHAR(1) DEFAULT 'N' NOT NULL;
UPDATE cm_class SET read_audited_yn = 'Y' WHERE code = 'User';

-- 객체에서 떨어진 파일은 객체를 되살릴 때를 위해 얼마 동안 남긴다.
ALTER TABLE cm_file ADD detached_at ${ts};
ALTER TABLE cm_file ADD detached_from VARCHAR(36);

CREATE INDEX ix_cm_history_class ON cm_object_history (class_code, action_type, changed_at);
