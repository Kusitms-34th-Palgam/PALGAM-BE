package com.palgam.application.user;

import com.palgam.api.user.dto.RecentSignalResponse;
import com.palgam.api.user.dto.UserMeResponse;
import com.palgam.application.block.JsonNodes;
import com.palgam.domain.analysis.BlockDetailSnapshot;
import com.palgam.domain.analysis.BlockDetailSnapshotRepository;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.BookmarkRepository;
import com.palgam.domain.user.RecentBlockView;
import com.palgam.domain.user.RecentBlockViewRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserQueryService {

    private final UserRepository userRepository;
    private final RecentBlockViewRepository recentBlockViewRepository;
    private final BlockRepository blockRepository;
    private final BlockDetailSnapshotRepository blockDetailSnapshotRepository;
    private final BookmarkRepository bookmarkRepository;

    public UserQueryService(UserRepository userRepository,
                            RecentBlockViewRepository recentBlockViewRepository,
                            BlockRepository blockRepository,
                            BlockDetailSnapshotRepository blockDetailSnapshotRepository,
                            BookmarkRepository bookmarkRepository) {
        this.userRepository = userRepository;
        this.recentBlockViewRepository = recentBlockViewRepository;
        this.blockRepository = blockRepository;
        this.blockDetailSnapshotRepository = blockDetailSnapshotRepository;
        this.bookmarkRepository = bookmarkRepository;
    }

    public UserMeResponse getMe(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        return UserMeResponse.from(user);
    }

    /**
     * 최근 조회한 Block 최신 20개, viewedAt 내림차순. businessDivision이 주어지면 그 사업부로
     * 먼저 필터링한 뒤 그 안에서 최신 20개를 뽑는다. {@code docs/specs/user-recent-signals.md} 참고.
     */
    public List<RecentSignalResponse> getRecentSignals(Long userId, BusinessDivision businessDivision) {
        List<RecentBlockView> views = businessDivision == null
                ? recentBlockViewRepository.findTop20ByUserIdOrderByViewedAtDesc(userId)
                : recentBlockViewRepository.findTop20ByUserIdAndBlockBusinessDivisionOrderByViewedAtDesc(
                        userId, businessDivision);
        if (views.isEmpty()) {
            return List.of();
        }

        List<Long> blockIds = views.stream().map(view -> view.getBlock().getId()).toList();
        Map<Long, Block> blocksById = blockRepository.findAllById(blockIds).stream()
                .collect(Collectors.toMap(Block::getId, Function.identity()));
        Map<Long, BlockDetailSnapshot> latestSnapshots = blockDetailSnapshotRepository.findLatestByBlockIds(blockIds).stream()
                .collect(Collectors.toMap(snapshot -> snapshot.getBlock().getId(), Function.identity()));
        Set<Long> bookmarkedBlockIds = new HashSet<>(bookmarkRepository.findBookmarkedBlockIds(userId, blockIds));

        return views.stream()
                .map(view -> toResponse(view, blocksById, latestSnapshots, bookmarkedBlockIds))
                .toList();
    }

    private RecentSignalResponse toResponse(RecentBlockView view,
                                            Map<Long, Block> blocksById,
                                            Map<Long, BlockDetailSnapshot> latestSnapshots,
                                            Set<Long> bookmarkedBlockIds) {
        Long blockId = view.getBlock().getId();
        Block block = blocksById.get(blockId);
        BlockDetailSnapshot snapshot = latestSnapshots.get(blockId);
        BigDecimal overallScore = snapshot == null ? null : snapshot.getOverallScore();

        return new RecentSignalResponse(
                blockId,
                block.getTitle(),
                block.getBusinessDivision(),
                overallScore,
                JsonNodes.toStringList(block.getKeywords()),
                bookmarkedBlockIds.contains(blockId),
                view.getViewedAt());
    }
}
