package com.palgam.domain.user;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.common.BaseEntity;
import com.palgam.domain.common.BusinessDivision;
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

    @Enumerated(EnumType.STRING)
    @Column(name = "business_division", length = 30)
    private BusinessDivision businessDivision;

    @Column(name = "last_visited_at")
    private Instant lastVisitedAt;

    @Column(name = "password_hash", length = 100, nullable = false)
    private String passwordHash;

    public User(String lgUserId, String name, String email, BusinessDivision businessDivision, String passwordHash) {
        this.lgUserId = lgUserId;
        this.name = name;
        this.email = email;
        this.businessDivision = businessDivision;
        this.passwordHash = passwordHash;
    }

    public void updateLastVisitedAt(Instant lastVisitedAt) {
        this.lastVisitedAt = lastVisitedAt;
    }

    public void changeBusinessDivision(BusinessDivision businessDivision) {
        this.businessDivision = businessDivision;
    }
}
