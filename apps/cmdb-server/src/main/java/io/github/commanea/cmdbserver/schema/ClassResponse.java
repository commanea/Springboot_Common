package io.github.commanea.cmdbserver.schema;

import java.util.List;

/**
 * 클래스와 모든 항목.
 *
 * @param definition 클래스
 * @param parentCode 상위 클래스의 코드
 * @param fields     물려받은 것을 포함한 항목
 */
public record ClassResponse(CiClass definition, String parentCode, List<ClassField> fields) {
}
