-- 따로 권한을 받은 역할만 보고 고칠 수 있는 항목.
ALTER TABLE cm_class_field ADD restricted_yn CHAR(1) DEFAULT 'N' NOT NULL;

-- 위젯의 모양에 날짜와 기준값을 살피는 것을 더한다.
UPDATE cm_attribute SET pattern = 'NUMBER|BAR|RECENT|DUE|SHORTAGE' WHERE code = 'widgetView';

-- 메일로 알린 객체. 조건에서 벗어나면 지워, 다시 해당하면 또 알린다.
CREATE TABLE sys_alert_sent (
    widget_id VARCHAR(36) NOT NULL,
    object_id VARCHAR(36) NOT NULL,
    sent_at   ${ts}       NOT NULL,
    CONSTRAINT pk_sys_alert_sent PRIMARY KEY (widget_id, object_id),
    CONSTRAINT fk_sys_alert_widget FOREIGN KEY (widget_id) REFERENCES cm_object (id) ON DELETE CASCADE,
    CONSTRAINT fk_sys_alert_object FOREIGN KEY (object_id) REFERENCES cm_object (id) ON DELETE CASCADE
) ${opts};
CREATE INDEX ix_sys_alert_object ON sys_alert_sent (object_id);
