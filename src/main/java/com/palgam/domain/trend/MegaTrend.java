package com.palgam.domain.trend;

import lombok.*;

import jakarta.persistence.*;

/** 홈과 필터에서 사용하는 관리 대상 메가 트렌드의 닫힌 목록. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "mega_trend")
public class MegaTrend {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", length = 50, nullable = false, unique = true)
    private String code;

    @Column(name = "name", length = 100, nullable = false, unique = true)
    private String name;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    public MegaTrend(String code, String name, String description, int sortOrder) {
        this.code = code;
        this.name = name;
        this.description = description;
        this.sortOrder = sortOrder;
    }

    public MegaTrend(String code, String name) {
        this(code, name, null, 0);
    }
}
