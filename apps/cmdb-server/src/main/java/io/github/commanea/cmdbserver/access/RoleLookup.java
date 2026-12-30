package io.github.commanea.cmdbserver.access;

/** 객체가 역할인지 확인한다. */
public interface RoleLookup {

    /**
     * 역할 객체인지 확인한다.
     *
     * @param objectId 객체 ID
     * @return 역할이면 {@code true}
     */
    boolean isRole(String objectId);
}
