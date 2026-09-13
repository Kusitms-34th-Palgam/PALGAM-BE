package com.palgam.domain.user;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.common.BaseEntity;

/** 사용자가 저장한 Block 포지셔닝 맵. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "positioning_map")
public class PositioningMap extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "name", length = 100, nullable = false)
    private String name;

    public PositioningMap(User user, String name) {
        this.user = user;
        this.name = name;
    }

    public void rename(String name) {
        this.name = name;
    }
}
