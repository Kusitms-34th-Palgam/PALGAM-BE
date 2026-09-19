package com.palgam.api.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.palgam.TestcontainersConfiguration;
import com.palgam.api.comment.dto.CommentItemResponse;
import com.palgam.api.comment.dto.CreateCommentResponse;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.common.ApiResponse;
import com.palgam.global.security.JwtProvider;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CommentIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private BlockRepository blockRepository;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User author;
    private String authorToken;
    private User other;
    private String otherToken;
    private Block blockA;
    private Block blockB;

    @BeforeEach
    void seedData() {
        author = saveUser("author");
        authorToken = jwtProvider.createAccessToken(author.getId());
        other = saveUser("other");
        otherToken = jwtProvider.createAccessToken(other.getId());

        blockA = blockRepository.save(new Block(
                "블록 A", null, BusinessDivision.LIVING_SOLUTION, null, JsonNodeFactory.instance.arrayNode()));
        blockB = blockRepository.save(new Block(
                "블록 B", null, BusinessDivision.LIVING_SOLUTION, null, JsonNodeFactory.instance.arrayNode()));
    }

    private User saveUser(String prefix) {
        long unique = System.nanoTime();
        return userRepository.save(new User(
                "comment-" + prefix + "-" + unique, prefix + " 사용자", "comment-" + prefix + "-" + unique + "@example.com",
                BusinessDivision.LIVING_SOLUTION, passwordEncoder.encode("password")));
    }

    private Long createComment(String token, Long blockId, String content) throws Exception {
        String body = mockMvc.perform(post("/api/comments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockId\":" + blockId + ",\"content\":\"" + content + "\"}"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readValue(body, new TypeReference<ApiResponse<CreateCommentResponse>>() {
                })
                .data().id();
    }

    private List<CommentItemResponse> list(String token, Long blockId) throws Exception {
        var requestBuilder = get("/api/comments").header("Authorization", "Bearer " + token);
        if (blockId != null) {
            requestBuilder = requestBuilder.param("blockId", String.valueOf(blockId));
        }
        String body = mockMvc.perform(requestBuilder).andReturn().getResponse().getContentAsString();
        return objectMapper.readValue(body, new TypeReference<ApiResponse<List<CommentItemResponse>>>() {
                })
                .data();
    }

    @Test
    @Transactional
    @DisplayName("댓글을 작성하면 id를 반환하고 목록에 나타난다")
    void createsCommentAndAppearsInList() throws Exception {
        mockMvc.perform(post("/api/comments")
                        .header("Authorization", "Bearer " + authorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockId\":" + blockA.getId() + ",\"content\":\"첫 댓글\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").isNumber());

        List<CommentItemResponse> items = list(authorToken, blockA.getId());
        assertThat(items).hasSize(1);
        assertThat(items.get(0).blockId()).isEqualTo(blockA.getId());
        assertThat(items.get(0).blockTitle()).isEqualTo("블록 A");
        assertThat(items.get(0).authorName()).isEqualTo("author 사용자");
        assertThat(items.get(0).content()).isEqualTo("첫 댓글");
        assertThat(items.get(0).isDeletable()).isTrue();
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 blockId로 작성하면 404를 반환한다")
    void creatingWithUnknownBlockReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/comments")
                        .header("Authorization", "Bearer " + authorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockId\":999999,\"content\":\"내용\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("BLOCK_001"));
    }

    @Test
    @Transactional
    @DisplayName("content가 공백이면 400을 반환한다")
    void creatingWithBlankContentReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/comments")
                        .header("Authorization", "Bearer " + authorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockId\":" + blockA.getId() + ",\"content\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"));
    }

    @Test
    @Transactional
    @DisplayName("본인 댓글을 삭제하면 목록에서 사라진다")
    void deletingOwnCommentRemovesFromList() throws Exception {
        Long commentId = createComment(authorToken, blockA.getId(), "삭제될 댓글");

        mockMvc.perform(delete("/api/comments/{commentId}", commentId)
                        .header("Authorization", "Bearer " + authorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertThat(list(authorToken, blockA.getId())).isEmpty();
    }

    @Test
    @Transactional
    @DisplayName("타인의 댓글을 삭제하려 하면 403을 반환한다")
    void deletingOthersCommentReturnsForbidden() throws Exception {
        Long commentId = createComment(authorToken, blockA.getId(), "author의 댓글");

        mockMvc.perform(delete("/api/comments/{commentId}", commentId)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("AUTH_003"));

        assertThat(list(authorToken, blockA.getId())).hasSize(1);
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 commentId를 삭제하려 하면 404를 반환한다")
    void deletingUnknownCommentReturnsNotFound() throws Exception {
        mockMvc.perform(delete("/api/comments/{commentId}", 999_999L)
                        .header("Authorization", "Bearer " + authorToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("COMMENT_001"));
    }

    @Test
    @Transactional
    @DisplayName("blockId를 지정하면 그 블록의 댓글만, 생략하면 전체 댓글을 반환한다")
    void filtersListByBlockIdOrReturnsAll() throws Exception {
        createComment(authorToken, blockA.getId(), "A에 대한 댓글");
        createComment(authorToken, blockB.getId(), "B에 대한 댓글");

        List<CommentItemResponse> onlyA = list(authorToken, blockA.getId());
        assertThat(onlyA).hasSize(1);
        assertThat(onlyA.get(0).blockId()).isEqualTo(blockA.getId());

        List<CommentItemResponse> all = list(authorToken, null);
        assertThat(all).hasSize(2);
    }

    @Test
    @Transactional
    @DisplayName("isDeletable은 요청한 사용자 기준으로 정확히 반영된다")
    void isDeletableReflectsRequestingUser() throws Exception {
        createComment(authorToken, blockA.getId(), "author의 댓글");

        List<CommentItemResponse> asAuthor = list(authorToken, blockA.getId());
        assertThat(asAuthor.get(0).isDeletable()).isTrue();

        List<CommentItemResponse> asOther = list(otherToken, blockA.getId());
        assertThat(asOther.get(0).isDeletable()).isFalse();
    }

    @Test
    @DisplayName("토큰 없이 요청하면 세 API 모두 401을 반환한다")
    void rejectsAllThreeEndpointsWithoutToken() throws Exception {
        mockMvc.perform(post("/api/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockId\":1,\"content\":\"x\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
        mockMvc.perform(delete("/api/comments/{commentId}", 1L))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
        mockMvc.perform(get("/api/comments"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }
}
