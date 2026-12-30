package io.github.commanea.cmdbserver.object.policy;

/** 특정 클래스에만 필요한 규칙. 빈으로 등록하면 객체를 저장하고 삭제할 때 적용된다. */
public interface ObjectPolicy {

    /**
     * 이 규칙을 적용할 변경인지 확인한다.
     *
     * @param change 변경
     * @return 적용하려면 {@code true}
     */
    boolean supports(ObjectChange change);

    /**
     * 저장하기 전에 검사한다. 막으려면 {@link io.github.commanea.cmdbserver.common.error.ApiException}을 던진다.
     *
     * @param change 변경
     */
    default void before(ObjectChange change) {
    }

    /**
     * 저장한 뒤 같은 트랜잭션에서 할 일을 한다.
     *
     * @param change 변경
     */
    default void after(ObjectChange change) {
    }
}
