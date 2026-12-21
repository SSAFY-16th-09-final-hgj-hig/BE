package com.segwanbiseo.server.domain.board;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.segwanbiseo.server.domain.board.repository.BoardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WithMockUser  // 모든 테스트 메서드를 인증된 사용자(user, ROLE_USER)로 실행하기
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class BoardApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BoardRepository boardRepository;

    @BeforeEach
    void setUp() {
        boardRepository.deleteAll();
    }

    @Test
    void 게시글을_작성하고_상세_조회하면_조회수가_증가한다() throws Exception {
        Long boardId = createBoard("제목", "내용", "홍길동");

        mockMvc.perform(get("/api/v1/boards/{boardId}", boardId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSuccess").value(true))
            .andExpect(jsonPath("$.result.title").value("제목"))
            .andExpect(jsonPath("$.result.writer").value("홍길동"))
            .andExpect(jsonPath("$.result.viewCount").value(1))
            .andExpect(jsonPath("$.result.createdAt").exists());
    }

    @Test
    void 게시글_목록은_최신순으로_페이징된다() throws Exception {
        createBoard("첫번째", "내용", "홍길동");
        createBoard("두번째", "내용", "홍길동");
        createBoard("세번째", "내용", "홍길동");

        mockMvc.perform(get("/api/v1/boards").param("page", "0").param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.content.length()").value(2))
            .andExpect(jsonPath("$.result.content[0].title").value("세번째"))
            .andExpect(jsonPath("$.result.content[0].content").doesNotExist())
            .andExpect(jsonPath("$.result.totalElements").value(3))
            .andExpect(jsonPath("$.result.hasNext").value(true));
    }

    @Test
    void 게시글을_수정하면_보낸_필드만_바뀐다() throws Exception {
        Long boardId = createBoard("제목", "내용", "홍길동");

        mockMvc.perform(patch("/api/v1/boards/{boardId}", boardId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"수정된 제목\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.result.boardId").value(boardId));

        mockMvc.perform(get("/api/v1/boards/{boardId}", boardId))
            .andExpect(jsonPath("$.result.title").value("수정된 제목"))
            .andExpect(jsonPath("$.result.content").value("내용"));
    }

    @Test
    void 삭제된_게시글은_조회되지_않는다() throws Exception {
        Long boardId = createBoard("제목", "내용", "홍길동");

        mockMvc.perform(delete("/api/v1/boards/{boardId}", boardId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.isSuccess").value(true));

        mockMvc.perform(get("/api/v1/boards/{boardId}", boardId))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("BOARD_404"));

        mockMvc.perform(get("/api/v1/boards"))
            .andExpect(jsonPath("$.result.totalElements").value(0));
    }

    @Test
    void 필수값이_없으면_검증_에러를_반환한다() throws Exception {
        mockMvc.perform(post("/api/v1/boards")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"\",\"content\":\"내용\",\"writer\":\"홍길동\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"))
            .andExpect(jsonPath("$.result[0].field").value("title"))
            .andExpect(jsonPath("$.result[0].message").value("제목은 필수입니다."));
    }

    @Test
    void 페이지_크기가_범위를_벗어나면_검증_에러를_반환한다() throws Exception {
        mockMvc.perform(get("/api/v1/boards").param("size", "1000"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("COMMON_400_1"))
            .andExpect(jsonPath("$.result[0].field").value("size"));
    }

    private Long createBoard(String title, String content, String writer) throws Exception {
        String body = """
            {"title":"%s","content":"%s","writer":"%s"}
            """.formatted(title, content, writer);

        String response = mockMvc.perform(post("/api/v1/boards")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        return ((Number) JsonPath.read(response, "$.result.boardId")).longValue();
    }
}
