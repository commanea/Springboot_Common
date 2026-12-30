package io.github.commanea.cmdbserver.schema;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * 속성의 등록과 수정 요청. 수정할 때는 코드, 자료형, 참조 대상을 바꾸지 못한다.
 *
 * @param code         코드
 * @param name         이름
 * @param description  설명
 * @param dataType     자료형
 * @param refClassCode 가리키는 클래스의 코드
 * @param codeGroup    코드 그룹
 * @param maxLength    최대 글자 수
 * @param minValue     최솟값
 * @param maxValue     최댓값
 * @param pattern      정규식
 * @param version      조회할 때 받은 수정 횟수. 수정할 때만 쓴다
 */
public record AttributeRequest(
        @NotBlank @Pattern(regexp = SchemaRules.CODE, message = SchemaRules.CODE_MESSAGE) String code,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @NotNull DataType dataType,
        String refClassCode,
        String codeGroup,
        @Min(1) Integer maxLength,
        @Digits(integer = 15, fraction = 5) BigDecimal minValue,
        @Digits(integer = 15, fraction = 5) BigDecimal maxValue,
        @Size(max = 200) String pattern,
        int version) {
}
