package io.github.commanea.cmdbserver.schema;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 클래스의 등록과 수정 요청. 수정할 때는 코드와 상위 클래스를 바꾸지 못한다.
 *
 * @param code          코드
 * @param name          이름
 * @param description   설명
 * @param icon          아이콘 이름
 * @param parentCode    상위 클래스의 코드
 * @param abstractClass 객체를 만들 수 없는 클래스인지 여부
 * @param sortOrder     순서
 * @param readAudited   조회할 때마다 감사 기록을 남기는지 여부
 * @param fields        이 클래스가 직접 정의하는 항목. 화면에 보일 순서대로 보낸다
 * @param version       조회할 때 받은 수정 횟수. 수정할 때만 쓴다
 */
public record ClassRequest(
        @NotBlank @Pattern(regexp = SchemaRules.CODE, message = SchemaRules.CODE_MESSAGE) String code,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @Size(max = 50) String icon,
        String parentCode,
        boolean abstractClass,
        int sortOrder,
        boolean readAudited,
        @NotNull @Size(max = 200) List<@Valid @NotNull FieldRequest> fields,
        int version) {

    /**
     * 항목 하나의 요청.
     *
     * @param id          항목 ID. 새 항목이면 비워 둔다
     * @param code        코드
     * @param name        이름
     * @param attributeId 속성 ID. 만든 뒤에는 바꾸지 못한다
     * @param title       대표 항목 여부
     * @param required    필수 여부
     * @param unique      중복 금지 여부
     * @param multiple    여러 값 여부
     * @param searchable  검색 여부
     * @param listed      목록 표시 여부
     * @param restricted  따로 권한을 받은 역할만 보고 고칠 수 있는 항목인지 여부
     */
    public record FieldRequest(
            String id,
            @NotBlank @Pattern(regexp = SchemaRules.CODE, message = SchemaRules.CODE_MESSAGE) String code,
            @NotBlank @Size(max = 100) String name,
            @NotBlank String attributeId,
            boolean title,
            boolean required,
            boolean unique,
            boolean multiple,
            boolean searchable,
            boolean listed,
            boolean restricted) {
    }
}
