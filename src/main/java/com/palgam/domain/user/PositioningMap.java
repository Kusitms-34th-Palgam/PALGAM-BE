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

    /**
     * 저장 당시 좌표 산식 버전.
     *
     * <p>3C는 질의·비교군·정규화 상한이 바뀔 때마다 버전을 올리고 이전 좌표와 같은 지도에서
     * 비교하지 않는다. 이 값이 없으면 저장된 좌표가 어느 산식에서 나왔는지 알 수 없다.
     * {@code NULL}은 산식 버전을 알 수 없는 과거 맵이다.</p>
     */
    @Column(name = "coordinate_formula_version", length = 100)
    private String coordinateFormulaVersion;

    public PositioningMap(User user, String name, String coordinateFormulaVersion) {
        this.user = user;
        this.name = name;
        this.coordinateFormulaVersion = coordinateFormulaVersion;
    }

    public void rename(String name) {
        this.name = name;
    }
}
