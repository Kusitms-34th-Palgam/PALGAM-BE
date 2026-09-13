package com.palgam.domain.user;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.collection.Block;
import com.palgam.domain.common.BaseEntity;

/** 사용자가 Block에 남긴 코멘트. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "comment")
public class Comment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "content", columnDefinition = "text", nullable = false)
    private String content;

    public Comment(Block block, User user, String content) {
        this.block = block;
        this.user = user;
        this.content = content;
    }

    public void updateContent(String content) {
        this.content = content;
    }
}
