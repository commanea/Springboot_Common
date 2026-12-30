package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/** 클래스 권한을 확인하고 객체를 관리한다. */
@Service
public class ObjectService {

    private final ObjectStore objectStore;
    private final ClassCatalogLoader catalogLoader;
    private final AccessGuard accessGuard;

    ObjectService(ObjectStore objectStore, ClassCatalogLoader catalogLoader, AccessGuard accessGuard) {
        this.objectStore = objectStore;
        this.catalogLoader = catalogLoader;
        this.accessGuard = accessGuard;
    }

    /**
     * 클래스의 객체를 나누지 않고 모두 조회한다. 부서나 메뉴처럼 전체를 한 화면에 보여 줄 때 쓴다.
     *
     * @param classCode 클래스 코드
     * @param filters   {@code 항목:연산:값} 형식의 조건
     * @param sort      정렬
     * @return 객체
     */
    @Transactional(readOnly = true)
    public List<ObjectView> all(String classCode, List<String> filters, String sort) {
        requireClass(classCode, Action.READ);
        return objectStore.all(classCode, filters, sort);
    }

    /**
     * 클래스와 하위 클래스의 객체를 찾는다. 볼 수 없는 하위 클래스는 뺀다.
     *
     * @param classCode 클래스 코드
     * @param keyword   검색어
     * @param filters   {@code 항목:연산:값} 형식의 조건
     * @param sort      정렬
     * @param page      페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<ObjectView> search(String classCode, String keyword, List<String> filters, String sort,
            PageRequest page) {
        requireClass(classCode, Action.READ);
        return objectStore.search(classCode, this::isReadable, keyword, filters, sort, page);
    }

    /**
     * 객체 하나를 조회한다.
     *
     * @param id 객체 ID
     * @return 객체
     */
    @Transactional(readOnly = true)
    public ObjectView get(String id) {
        requireObject(id, Action.READ);
        return objectStore.get(id);
    }

    /**
     * 객체를 등록한다.
     *
     * @param classCode 클래스 코드
     * @param request   값
     * @return 등록한 객체
     */
    @Transactional
    public ObjectView create(String classCode, Map<String, JsonNode> request) {
        requireClass(classCode, Action.CREATE);
        return objectStore.create(classCode, request, Set.of());
    }

    /**
     * 객체를 수정한다. 요청에 없는 항목은 그대로 둔다.
     *
     * @param id      객체 ID
     * @param request 값과 수정 횟수
     * @return 수정한 객체
     */
    @Transactional
    public ObjectView update(String id, ObjectRequest request) {
        requireObject(id, Action.UPDATE);
        return objectStore.update(id, request);
    }

    /**
     * 여러 객체를 한꺼번에 수정한다. 하나라도 실패하면 모두 되돌린다.
     *
     * @param request 객체별 수정 내용
     * @return 수정한 객체
     */
    @Transactional
    public List<ObjectView> updateAll(BulkUpdateRequest request) {
        return request.items().stream()
                .map(item -> update(item.id(), new ObjectRequest(item.values(), item.version()))).toList();
    }

    /**
     * 객체를 삭제한다.
     *
     * @param id      객체 ID
     * @param version 조회할 때 받은 수정 횟수
     */
    @Transactional
    public void delete(String id, int version) {
        requireObject(id, Action.DELETE);
        objectStore.delete(id, version);
    }

    /**
     * 변경 이력을 최근 것부터 조회한다.
     *
     * @param id   객체 ID
     * @param page 페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<ObjectHistory> history(String id, PageRequest page) {
        requireObject(id, Action.READ);
        return objectStore.history(id, page);
    }

    /**
     * 이 객체를 가리키는 객체 중 볼 수 있는 것을 조회한다.
     *
     * @param id   객체 ID
     * @param page 페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<ObjectReference> references(String id, PageRequest page) {
        requireObject(id, Action.READ);
        return objectStore.references(id, this::isReadable, page);
    }

    /**
     * 삭제한 객체를 최근 것부터 조회한다. 하위 클래스의 객체도 나온다.
     *
     * @param classCode 클래스 코드
     * @param page      페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<DeletedObject> deleted(String classCode, PageRequest page) {
        requireClass(classCode, Action.READ);
        return objectStore.deleted(classCode, this::isReadable, page);
    }

    /**
     * 삭제한 객체를 되살린다. 등록할 권한이 필요하다.
     *
     * @param id 객체 ID
     * @return 되살린 결과
     */
    @Transactional
    public RestoreResult restore(String id) {
        requireClass(objectStore.deletedClassCode(id), Action.CREATE);
        return objectStore.restore(id);
    }

    private void requireClass(String classCode, Action action) {
        accessGuard.require(catalogLoader.load().require(classCode), action);
    }

    private void requireObject(String id, Action action) {
        accessGuard.require(objectStore.classOf(id), action);
    }

    private boolean isReadable(CiClass ciClass) {
        return accessGuard.can(ciClass, Action.READ);
    }
}
