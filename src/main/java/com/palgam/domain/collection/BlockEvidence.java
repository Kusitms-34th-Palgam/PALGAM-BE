package com.palgam.domain.collection;

import lombok.*;

import jakarta.persistence.*;
import java.time.Instant;


/** Block 분류와 분석에 사용한 외부 수집 근거. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_evidence")
public class BlockEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "channel_id", nullable = false)
    private Channel channel;

    @Column(name = "source_title", length = 500)
    private String sourceTitle;

    @Column(name = "source_url", columnDefinition = "text", nullable = false)
    private String sourceUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", length = 20, nullable = false)
    private SourceType sourceType;

    @Column(name = "content", columnDefinition = "text")
    private String content;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "collected_at", nullable = false)
    private Instant collectedAt;

    public BlockEvidence(
            Block block,
            Channel channel,
            String sourceTitle,
            String sourceUrl,
            SourceType sourceType,
            String content,
            Instant publishedAt,
            Instant collectedAt
    ) {
        this.block = block;
        this.channel = channel;
        this.sourceTitle = sourceTitle;
        this.sourceUrl = sourceUrl;
        this.sourceType = sourceType;
        this.content = content;
        this.publishedAt = publishedAt;
        this.collectedAt = collectedAt;
    }
}
