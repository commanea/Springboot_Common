-- 화면의 용어 "클래스"를 "개체유형"으로 바꾼다. 메뉴의 이름은 변경 이력이 남도록 서버가 시작할 때 바꾼다.
UPDATE cm_class_field SET name = '대상 개체유형'
WHERE code = 'target' AND system_yn = 'Y' AND name = '대상 클래스';
