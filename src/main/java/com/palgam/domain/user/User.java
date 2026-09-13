package com.palgam.domain.user;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.common.BaseEntity;
import java.time.Instant;

/** PALGAM에 로그인한 사용자. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "users")
public class User extends BaseEntity {

    @jakarta.persistence.Id
    @jakarta.persistence.GeneratedValue(strategy = jakarta.persistence.GenerationType.IDENTITY)
    private Long id;

    @Column(name = "lg_user_id", length = 100, nullable = false, unique = true)
    private String lgUserId;

    @Column(name = "name", length = 100, nullable = false)
    private String name;

    @Column(name = "email", length = 255, unique = true)
    private String email;

    @Column(name = "business_division", length = 30)
    private String businessDivision;

    @Column(name = "last_visited_at")
    private Instant lastVisitedAt;

    public User(String lgUserId, String name, String email, String businessDivision) {
        this.lgUserId = lgUserId;
        this.name = name;
        this.email = email;
        this.businessDivision = businessDivision;
    }

    public void updateLastVisitedAt(Instant lastVisitedAt) {
        this.lastVisitedAt = lastVisitedAt;
    }
}
