package io.github.commanea.cmdbserver.object.policy;

import java.util.List;

/** 저장된 객체가 가리키는 대상을 읽는다. */
public interface ReferenceReader {

    /**
     * 항목이 가리키는 객체를 찾는다.
     *
     * @param objectId  객체 ID
     * @param fieldCode 항목 코드
     * @return 가리키는 객체의 ID
     */
    List<String> references(String objectId, String fieldCode);
}
