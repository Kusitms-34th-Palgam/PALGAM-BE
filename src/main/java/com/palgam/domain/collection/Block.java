package com.palgam.domain.collection;

import lombok.*;

import jakarta.persistence.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.domain.common.BaseEntity;
import com.palgam.domain.common.BusinessDivision;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 화면에 표시되는 탐색 카드이자 Python 수집 파이프라인의 저장 단위. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block")
public class Block extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", length = 200, nullable = false)
    private String title;

    @Column(name = "summary", columnDefinition = "text")
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(name = "business_division", length = 30, nullable = false)
    private BusinessDivision businessDivision;

    @Enumerated(EnumType.STRING)
    @Column(name = "relation_type", length = 20)
    private RelationType relationType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "keywords", columnDefinition = "jsonb", nullable = false)
    private JsonNode keywords = JsonNodeFactory.instance.arrayNode();

    public Block(
            String title,
            String summary,
            BusinessDivision businessDivision,
            RelationType relationType,
            JsonNode keywords
    ) {
        this.title = title;
        this.summary = summary;
        this.businessDivision = businessDivision;
        this.relationType = relationType;
        this.keywords = keywords == null ? JsonNodeFactory.instance.arrayNode() : keywords;
    }
}
