package com.palgam.application.bookmark;

import com.palgam.api.bookmark.dto.BookmarkItemResponse;
import com.palgam.api.bookmark.dto.BookmarkListResponse;
import com.palgam.application.block.JsonNodes;
import com.palgam.domain.analysis.BlockDetailSnapshot;
import com.palgam.domain.analysis.BlockDetailSnapshotRepository;
import com.palgam.domain.analysis.BlockDetailStatus;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.user.BookmarkRepository;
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
    private final BlockDetailSnapshotRepository blockDetailSnapshotRepository;

    public BookmarkService(BookmarkRepository bookmarkRepository,
                           BlockRepository blockRepository,
                           BlockDetailSnapshotRepository blockDetailSnapshotRepository) {
        this.bookmarkRepository = bookmarkRepository;
        this.blockRepository = blockRepository;
        this.blockDetailSnapshotRepository = blockDetailSnapshotRepository;
    }

    /**
     * 존재 확인과 삽입을 한 트랜잭션의 두 단계로 나누지 않는다 — 동시 등록 요청 사이에
     * 경쟁이 생기면 나중 요청이 unique 제약 위반으로 실패할 수 있다. 삽입 자체를
     * {@code ON CONFLICT DO NOTHING}으로 원자적으로 처리해 항상 성공하게 한다.
     */
    @Transactional
    public void register(Long userId, Long blockId) {
        if (!blockRepository.existsById(blockId)) {
            throw new BusinessException(ErrorCode.BLOCK_NOT_FOUND, Map.of("blockId", blockId));
        }
        bookmarkRepository.insertIgnoringConflict(userId, blockId);
    }

    @Transactional
    public void unregister(Long userId, Long blockId) {
        bookmarkRepository.deleteByUserIdAndBlockId(userId, blockId);
    }

    public BookmarkListResponse list(Long userId, String keyword) {
        List<Block> blocks = bookmarkRepository.searchBookmarkedBlocks(userId, keyword);
        List<Long> blockIds = blocks.stream().map(Block::getId).toList();

        Map<Long, BlockDetailSnapshot> latestSnapshots = blockIds.isEmpty()
                ? Map.of()
                : blockDetailSnapshotRepository.findLatestByBlockIds(blockIds).stream()
                        .collect(Collectors.toMap(snapshot -> snapshot.getBlock().getId(), Function.identity()));

        List<BookmarkItemResponse> items = blocks.stream()
                .map(block -> toItem(block, latestSnapshots.get(block.getId())))
                .toList();

        return new BookmarkListResponse(items, items.size());
    }

    private BookmarkItemResponse toItem(Block block, BlockDetailSnapshot snapshot) {
        return new BookmarkItemResponse(
                block.getId(),
                block.getTitle(),
                block.getBusinessDivision(),
                JsonNodes.toStringList(block.getKeywords()),
                snapshot == null ? null : snapshot.getOverallScore(),
                assessmentNotice(snapshot));
    }

    private String assessmentNotice(BlockDetailSnapshot snapshot) {
        if (snapshot == null) {
            return null;
        }
        return snapshot.getStatus() == BlockDetailStatus.NOT_COMPARABLE
                ? snapshot.getStatusReason()
                : snapshot.getOverallSummary();
    }
}
