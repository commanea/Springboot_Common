-- 기본 데이터를 어디까지 넣었는지 기록한다.
CREATE TABLE sys_setup (
    step_no    INTEGER NOT NULL,
    applied_at ${ts}   NOT NULL,
    CONSTRAINT pk_sys_setup PRIMARY KEY (step_no)
) ${opts};
