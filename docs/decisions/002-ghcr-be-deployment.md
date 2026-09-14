# 002. main 병합 시 GHCR 이미지로 BE 배포

## 배경

가비아 서버는 코드 빌드 환경이 아니라 실행 환경으로 유지한다. `main`은 실제 배포
기준 브랜치이며, 일반 PR 검증에는 배포 자격증명을 제공하지 않는다.

## 결정

- GitHub Actions가 `main` push에서 테스트 후 BE 이미지를 GHCR에
  `sha-<commit>` 불변 태그로 게시한다.
- 서버는 SSH를 통해 전달된 해당 태그만 pull해 Docker Compose로 PostgreSQL과 BE를
  실행한다.
- PostgreSQL은 Compose 내부 네트워크에만 두고, BE는 서버 loopback `127.0.0.1:8080`에만
  바인딩한다. 공개 HTTPS는 추후 reverse proxy에서 담당한다.
- 서버의 GHCR 읽기 토큰과 DB 자격증명은 `/opt/palgam/env/be.env`에만 둔다.

## 대안

- 서버에서 `git pull`과 Gradle 빌드: 실행 서버의 도구·의존성 차이와 빌드 부하 때문에
  선택하지 않는다.
- 가변 `latest` 태그 배포: 어떤 커밋이 실행 중인지 확인·롤백할 수 없어 선택하지 않는다.

## 결과

커밋 SHA로 실행 버전을 식별하고 이전 SHA를 다시 배포해 롤백할 수 있다. 첫 운영 배포 전에는
전용 SSH 배포 키, 서버 환경 파일, GHCR package read 권한을 구성해야 한다. GitHub Actions는
고정된 `ubuntu@/opt/palgam` 경로로만 배포한다.
