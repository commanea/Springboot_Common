-- 글 자료형의 기본 속성을 한국의 업무 프로그램에서 흔히 쓰는 이름으로 바꾼다. 관리자가 직접 바꾼 이름은 그대로 둔다.
UPDATE cm_attribute SET name = '한 줄 텍스트' WHERE code = 'text' AND name = '짧은 글';
UPDATE cm_attribute SET name = '여러 줄 텍스트' WHERE code = 'longText' AND name = '긴 글';
UPDATE cm_attribute SET name = '서식 있는 텍스트' WHERE code = 'richText' AND name = '서식 있는 글';
UPDATE cm_attribute SET name = '설명 텍스트' WHERE code = 'paragraph' AND name = '한 문단 글';
