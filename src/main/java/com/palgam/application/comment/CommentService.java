package com.palgam.application.comment;

import com.palgam.api.comment.dto.CommentItemResponse;
import com.palgam.api.comment.dto.CreateCommentRequest;
import com.palgam.api.comment.dto.CreateCommentResponse;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.user.Comment;
import com.palgam.domain.user.CommentRepository;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final BlockRepository blockRepository;
    private final UserRepository userRepository;

    public CommentService(CommentRepository commentRepository,
                          BlockRepository blockRepository,
                          UserRepository userRepository) {
        this.commentRepository = commentRepository;
        this.blockRepository = blockRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CreateCommentResponse create(Long userId, CreateCommentRequest request) {
        Block block = blockRepository.findById(request.blockId())
                .orElseThrow(() -> new BusinessException(ErrorCode.BLOCK_NOT_FOUND, Map.of("blockId", request.blockId())));
        Comment comment = commentRepository.save(
                new Comment(block, userRepository.getReferenceById(userId), request.content()));
        return new CreateCommentResponse(comment.getId());
    }

    /** 작성자 본인만 삭제할 수 있다. 타인의 댓글을 지우려 하면 403이다. */
    @Transactional
    public void delete(Long userId, Long commentId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new BusinessException(ErrorCode.COMMENT_NOT_FOUND, Map.of("commentId", commentId)));
        if (!comment.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        commentRepository.delete(comment);
    }

    public List<CommentItemResponse> list(Long userId, Long blockId) {
        return commentRepository.findAllWithBlockAndUser(blockId).stream()
                .map(comment -> toItem(comment, userId))
                .toList();
    }

    private CommentItemResponse toItem(Comment comment, Long userId) {
        return new CommentItemResponse(
                comment.getId(),
                comment.getBlock().getId(),
                comment.getBlock().getTitle(),
                comment.getUser().getName(),
                comment.getContent(),
                comment.getCreatedAt(),
                comment.getUser().getId().equals(userId));
    }
}
