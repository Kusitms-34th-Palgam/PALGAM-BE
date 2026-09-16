package com.palgam.domain.positioning;

import lombok.*;

import jakarta.persistence.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 비교군을 구성하는 회사의 기준 정보.
 *
 * <p>{@code companyKey}는 설정과 관측이 공유하는 안정 키이며 표시명이 아니다.
 * 뉴스 검색 별칭과 특허 출원인 별칭은 같지 않으므로 분리해 보존한다.</p>
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "competitive_company")
public class CompetitiveCompany {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_key", length = 100, nullable = false)
    private String companyKey;

    @Column(name = "display_name", length = 100, nullable = false)
    private String displayName;

    /** LG 여부. 한 Block의 비교군에는 정확히 한 회사만 {@code true}다. */
    @Column(name = "is_lg", nullable = false)
    private boolean lg;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "news_aliases", columnDefinition = "jsonb", nullable = false)
    private JsonNode newsAliases = JsonNodeFactory.instance.arrayNode();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "patent_aliases", columnDefinition = "jsonb", nullable = false)
    private JsonNode patentAliases = JsonNodeFactory.instance.arrayNode();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
