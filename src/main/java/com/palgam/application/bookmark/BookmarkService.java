package com.palgam.application.bookmark;

import com.palgam.api.bookmark.dto.BookmarkItemResponse;
import com.palgam.api.bookmark.dto.BookmarkListResponse;
import com.palgam.application.block.JsonNodes;
import com.palgam.domain.analysis.BlockAnalysis;
import com.palgam.domain.analysis.BlockAnalysisRepository;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.user.Bookmark;
import com.palgam.domain.user.BookmarkRepository;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 북마크 등록/해제/목록 조회. 등록·해제 모두 존재 여부와 무관하게 성공으로 끝나는
 * idempotent 연산이다 — 이미 북마크된 걸 다시 등록하거나, 없는 걸 해제해도 에러가 아니다.
 */
@Service
@Transactional(readOnly = true)
public class BookmarkService {

    private final BookmarkRepository bookmarkRepository;
    private final BlockRepository blockRepository;
    private final BlockAnalysisRepository blockAnalysisRepository;
    private final UserRepository userRepository;

    public BookmarkService(BookmarkRepository bookmarkRepository,
                           BlockRepository blockRepository,
                           BlockAnalysisRepository blockAnalysisRepository,
                           UserRepository userRepository) {
        this.bookmarkRepository = bookmarkRepository;
        this.blockRepository = blockRepository;
        this.blockAnalysisRepository = blockAnalysisRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void register(Long userId, Long blockId) {
        if (bookmarkRepository.existsByUserIdAndBlockId(userId, blockId)) {
            return;
        }
        Block block = blockRepository.findById(blockId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BLOCK_NOT_FOUND, Map.of("blockId", blockId)));
        bookmarkRepository.save(new Bookmark(userRepository.getReferenceById(userId), block));
    }

    @Transactional
    public void unregister(Long userId, Long blockId) {
        bookmarkRepository.deleteByUserIdAndBlockId(userId, blockId);
    }

    public BookmarkListResponse list(Long userId, String keyword) {
        List<Block> blocks = bookmarkRepository.searchBookmarkedBlocks(userId, keyword);
        List<Long> blockIds = blocks.stream().map(Block::getId).toList();

        Map<Long, BlockAnalysis> latestAnalyses = blockIds.isEmpty()
                ? Map.of()
                : blockAnalysisRepository.findLatestByBlockIds(blockIds).stream()
                        .collect(Collectors.toMap(analysis -> analysis.getBlock().getId(), Function.identity()));

        List<BookmarkItemResponse> items = blocks.stream()
                .map(block -> toItem(block, latestAnalyses.get(block.getId())))
                .toList();

        return new BookmarkListResponse(items, items.size());
    }

    private BookmarkItemResponse toItem(Block block, BlockAnalysis analysis) {
        return new BookmarkItemResponse(
                block.getId(),
                block.getTitle(),
                block.getRelationType(),
                JsonNodes.toStringList(block.getKeywords()),
                analysis == null ? null : JsonNodes.toPlainValue(analysis.getLgConnection()));
    }
}
