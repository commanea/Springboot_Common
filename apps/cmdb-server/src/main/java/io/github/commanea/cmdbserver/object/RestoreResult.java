package io.github.commanea.cmdbserver.object;

/**
 * 되살린 결과.
 *
 * @param object    되살린 객체
 * @param lostFiles 보관 기간이 지나 되살리지 못한 첨부의 수
 */
public record RestoreResult(ObjectView object, int lostFiles) {
}
