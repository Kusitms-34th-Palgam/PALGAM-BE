# 엔티티 보일러플레이트에 Lombok 사용

## 배경

ERD 기반 엔티티는 필드 수가 많고 읽기 전용 접근자가 반복된다. 수동 getter와 JPA용 기본 생성자를 계속 작성하면 모델의 실제 매핑 규칙보다 반복 코드가 더 커진다.

## 결정

- 엔티티와 공통 감사 엔티티는 `@Getter`, `@NoArgsConstructor(access = AccessLevel.PROTECTED)`를 사용한다.
- JPA가 요구하는 기본 생성자는 `protected`로 유지한다.
- 상태 변경은 필요한 도메인 메서드로만 제공한다. 엔티티에 `@Setter`, `@Data`, `@AllArgsConstructor`는 사용하지 않는다.
- 생성에 필요한 의미 있는 생성자는 명시적으로 작성한다. 연관관계·감사 필드·식별자는 생성자 입력으로 외부에 노출하지 않는다.
- 반복되는 JPA 어노테이션 import는 `jakarta.persistence.*`, Lombok import는 `lombok.*`로 묶어 엔티티 선언부의 import 잡음을 줄인다.

## 대안과 트레이드오프

- 수동 getter/기본 생성자: Lombok 의존성이 없어 명시적이지만, 모델 수가 늘수록 반복 코드와 수정 누락 위험이 커진다.
- `@Data`: equals/hashCode, toString, setter까지 함께 생성해 LAZY 연관관계 로딩과 엔티티 변경을 의도치 않게 유발할 수 있어 사용하지 않는다.

## 되돌리는 비용

낮다. Lombok 어노테이션을 수동 메서드로 치환하면 되며 DB 스키마나 API 계약에는 영향이 없다.
