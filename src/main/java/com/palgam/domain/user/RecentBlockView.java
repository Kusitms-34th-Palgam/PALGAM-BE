package com.palgam.domain.user;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.collection.Block;
import java.time.Instant;

/** 사용자가 마지막으로 연 Block의 시각. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "recent_block_view")
public class RecentBlockView {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @Column(name = "viewed_at", nullable = false)
    private Instant viewedAt;

    public RecentBlockView(User user, Block block, Instant viewedAt) {
        this.user = user;
        this.block = block;
        this.viewedAt = viewedAt;
    }

    public void markViewedAt(Instant viewedAt) {
        this.viewedAt = viewedAt;
    }
}
