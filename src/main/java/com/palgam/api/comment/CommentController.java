package com.palgam.api.comment;

import com.palgam.api.comment.dto.CommentItemResponse;
import com.palgam.api.comment.dto.CreateCommentRequest;
import com.palgam.api.comment.dto.CreateCommentResponse;
import com.palgam.application.comment.CommentService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/comments")
@Tag(name = "Comment", description = "댓글 작성/삭제/목록 조회")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping
    @Operation(summary = "댓글 작성", description = "인증된 사용자 본인 명의로 Block에 댓글을 작성한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<CreateCommentResponse> create(
            @AuthenticationPrincipal Long memberId, @Valid @RequestBody CreateCommentRequest request) {
        return ApiResponse.ok(commentService.create(memberId, request));
    }

    @DeleteMapping("/{commentId}")
    @Operation(summary = "댓글 삭제", description = "작성자 본인의 댓글만 삭제할 수 있다. 타인의 댓글을 삭제하려 하면 403이다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> delete(@AuthenticationPrincipal Long memberId, @PathVariable Long commentId) {
        commentService.delete(memberId, commentId);
        return ApiResponse.ok();
    }

    @GetMapping
    @Operation(summary = "댓글 목록 조회",
            description = "blockId를 생략하면 전체 댓글, 지정하면 해당 Block의 댓글만 최신순으로 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<CommentItemResponse>> list(
            @AuthenticationPrincipal Long memberId,
            @Parameter(description = "생략하면 전체 Block의 댓글을 반환") @RequestParam(required = false) Long blockId) {
        return ApiResponse.ok(commentService.list(memberId, blockId));
    }
}
