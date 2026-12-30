-- 객체를 읽은 사람. 한 사람은 한 번만 센다.
CREATE TABLE cm_object_view (
    object_id VARCHAR(36) NOT NULL,
    user_id   VARCHAR(36) NOT NULL,
    viewed_at ${ts}       NOT NULL,
    CONSTRAINT pk_cm_object_view PRIMARY KEY (object_id, user_id),
    CONSTRAINT fk_cm_view_object FOREIGN KEY (object_id) REFERENCES cm_object (id)
) ${opts};
