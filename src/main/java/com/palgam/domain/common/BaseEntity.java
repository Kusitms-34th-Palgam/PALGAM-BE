package com.palgam.domain.common;

import lombok.*;

import jakarta.persistence.*;
import java.time.Instant;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 공통 생성·수정 시각을 갖는 엔티티의 기반 클래스.
 *
 * <p>스키마의 생성·수정 시각은 Spring이 아닌 Flyway가 소유한다. 따라서
 * 이 클래스에는 DB 기본값이나 트리거를 두지 않고, Spring이 직접 저장하는
 * 엔티티에 대해서만 JPA auditing으로 값을 채운다.</p>
 */
@MappedSuperclass
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
