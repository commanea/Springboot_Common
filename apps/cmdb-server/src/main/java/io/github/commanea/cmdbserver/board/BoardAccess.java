package io.github.commanea.cmdbserver.board;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.file.FileReadRule;
import io.github.commanea.cmdbserver.object.ObjectStore;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.policy.ReferenceReader;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 게시판의 역할과 작성자로 권한을 정한다. 자원 {@link Resources#BOARD}가 있으면 역할과 관계없이 관리할 수 있다. */
@Component
class BoardAccess implements FileReadRule {

    private final ObjectStore objectStore;
    private final ReferenceReader referenceReader;
    private final AccessGuard accessGuard;
    private final CurrentUserProvider currentUserProvider;

    BoardAccess(ObjectStore objectStore, ReferenceReader referenceReader, AccessGuard accessGuard,
            CurrentUserProvider currentUserProvider) {
        this.objectStore = objectStore;
        this.referenceReader = referenceReader;
        this.accessGuard = accessGuard;
        this.currentUserProvider = currentUserProvider;
    }

    /**
     * 읽을 수 있는 게시판을 순서대로 조회한다.
     *
     * @return 게시판
     */
    List<Board> readableBoards() {
        Set<String> roles = currentRoles();
        return objectStore.all(Board.CLASS_CODE, field -> true, List.of(), "sortOrder").stream().map(Board::of)
                .filter(board -> canRead(board, roles)).toList();
    }

    /**
     * 읽을 수 있는 게시판을 찾는다.
     *
     * @param boardId 게시판 ID
     * @return 게시판
     * @throws ApiException 없거나 읽을 수 없는 경우. 둘을 구분해 알리지 않는다
     */
    Board requireBoard(String boardId) {
        Board board = Board.of(requireObject(Board.CLASS_CODE, boardId));
        if (!canRead(board, currentRoles())) {
            throw ApiException.notFound();
        }
        return board;
    }

    /**
     * 객체를 찾는다. 다른 클래스의 객체이면 없는 것으로 본다.
     *
     * @param classCode 클래스 코드
     * @param id        객체 ID
     * @return 객체
     */
    ObjectView requireObject(String classCode, String id) {
        if (!objectStore.classOf(id).code().equals(classCode)) {
            throw ApiException.notFound();
        }
        return objectStore.get(id);
    }

    /**
     * 글을 쓸 수 있는지 확인한다.
     *
     * @param board 읽을 수 있는 게시판
     * @return 쓸 수 있으면 {@code true}
     */
    boolean canWrite(Board board) {
        return canManage(Action.CREATE) || includes(board.writeRoles(), currentRoles());
    }

    /**
     * 글이나 댓글을 고치거나 지울 수 있는지 확인한다.
     *
     * @param written 글이나 댓글
     * @param action  동작
     * @return 작성자이거나 관리 권한이 있으면 {@code true}
     */
    boolean canChange(ObjectView written, Action action) {
        String userId = currentUserProvider.require().id();
        return userId != null && userId.equals(written.createdById()) || canManage(action);
    }

    /**
     * 게시판을 관리할 수 있는지 확인한다.
     *
     * @param action 동작
     * @return 할 수 있으면 {@code true}
     */
    boolean canManage(Action action) {
        return currentUserProvider.require().permissions().allows(Resources.BOARD, action);
    }

    /**
     * 조건을 만족하지 않으면 거부한다.
     *
     * @param allowed 허용 여부
     */
    void check(boolean allowed) {
        if (!allowed) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    @Override
    public boolean canRead(String classCode, String objectId) {
        return classCode.equals(PostService.CLASS_CODE)
                && referenceReader.references(objectId, PostService.BOARD).stream()
                        .map(boardId -> Board.of(objectStore.get(boardId)))
                        .anyMatch(board -> canRead(board, currentRoles()));
    }

    private boolean canRead(Board board, Set<String> roles) {
        return canManage(Action.READ) || board.enabled() && includes(board.readRoles(), roles);
    }

    private static boolean includes(Set<String> allowed, Collection<String> roles) {
        return allowed.isEmpty() || roles.stream().anyMatch(allowed::contains);
    }

    private Set<String> currentRoles() {
        CurrentUser user = currentUserProvider.require();
        return user.id() == null ? Set.of() : Set.copyOf(referenceReader.references(user.id(), "roles"));
    }
}
