package io.github.commanea.cmdbserver.board;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 조회수와 댓글 수의 SQL. */
@Mapper
interface BoardMapper {

    /**
     * 글마다 센 개수.
     *
     * @param postId 글 ID
     * @param total  개수
     */
    record PostCount(String postId, long total) {
    }

    int countView(@Param("postId") String postId, @Param("userId") String userId);

    void insertView(@Param("postId") String postId, @Param("userId") String userId, @Param("now") Instant now);

    void deleteViews(String postId);

    List<PostCount> countViews(@Param("postIds") List<String> postIds);

    List<PostCount> countComments(@Param("fieldId") String fieldId, @Param("postIds") List<String> postIds);
}
