package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.common.Hashes;

/** 중복 금지 항목의 값을 색인에 넣을 형식으로 바꾼다. */
public final class UniqueKeys {

    private UniqueKeys() {
    }

    /**
     * 값의 해시를 구한다. 숫자는 표기가 달라도 크기가 같으면 같은 값이 된다.
     *
     * @param value 저장할 값
     * @return 해시
     */
    public static String of(StoredValue value) {
        if (value.numberValue() != null) {
            return Hashes.sha256(value.numberValue().stripTrailingZeros().toPlainString());
        }
        return Hashes.sha256(value.timeValue() != null ? value.timeValue().toString() : value.textValue());
    }
}
