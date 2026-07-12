# Backend Git Convention

## 브랜치 포맷

```text
Feature/{이슈번호}-{짧은-설명}
```

예시:

```text
Feature/5-add-login-token-refresh
```

## 커밋 메시지 포맷

```text
<타입> : <설명>
<타입> ( #이슈번호 ) : <설명>
```

## 타입

- `feat`: 새로운 기능 추가
- `fix`: 버그 수정
- `refactor`: 코드 리팩토링
- `chore`: 빌드, 설정 파일 수정
- `docs`: 문서 수정
- `test`: 테스트 코드 추가 또는 수정
- `perf`: 성능 개선
- `style`: 코드 포맷 또는 스타일 변경
- `build`: 빌드 파일 또는 외부 종속성 변경
- `ci`: CI 설정 변경
- `revert`: 이전 변경 되돌리기
- `rename`: 파일 또는 폴더명 변경
- `remove`: 파일 삭제

## 예시

```text
feat ( #72 ) : 인덱스 추가
fix : Rate Limit과 코드 만료 시간의 불일치 해결
```

## 규칙

- 타입과 콜론(`:`) 사이에는 공백을 둡니다.
- 이슈 번호는 `( #번호 )` 형식을 사용합니다.
- 설명은 한글로 작성합니다.
- 이슈 본문은 필요한 내용만 간결하게 작성합니다.
- 커밋은 사용자가 요청할 때만 합니다.
- 푸시는 사용자가 요청하지 않으면 하지 않습니다.

## 푸시 단위 릴리즈 태그 절차

`main` 또는 배포 대상 브랜치로 푸시할 변경 묶음이 릴리즈 태그 대상이면 아래 순서를 반드시 지킵니다.

1. 이번 푸시에 포함될 기능, 수정, 검증 결과, 관련 커밋 범위를 확인합니다.
2. Notion `백엔드 Relase Note`에 해당 푸시 단위의 릴리즈 노트를 먼저 생성하거나 수정합니다.
3. 릴리즈 노트에는 버전, 배포 날짜, 상태(`STAG`, `PROD`), 타입, DB 마이그레이션 여부, 검증 결과, 관련 이슈 번호, 푸시 범위와 관련 커밋을 기록합니다.
4. Notion 릴리즈 노트 반영을 확인한 뒤에만 GitHub 태그를 생성하고 푸시합니다.
5. 태그 이름은 Notion 릴리즈 노트의 `버전` 값과 정확히 일치시킵니다.
6. 태그 대상은 해당 푸시 범위의 마지막 커밋 또는 PR merge commit으로 지정합니다. 후속 커밋이 이미 `main` 또는 배포 대상 브랜치에 있으면 단순히 `HEAD`에 태그를 달지 않습니다.
7. 태그 푸시 후 `git ls-remote --tags origin`으로 원격 태그와 peeled ref가 의도한 커밋을 가리키는지 확인합니다.

예시:

```bash
git fetch --tags origin
git tag -a v1.1.0 <push-range-final-commit> -m "Whispy backend v1.1.0"
git push origin refs/tags/v1.1.0
git ls-remote --tags origin "refs/tags/v1.1.0*"
```

Notion 릴리즈 노트를 갱신하기 전에는 태그를 생성하지 않습니다.

## 로컬 Git Hooks

이 저장소는 repo-local hook을 `.githooks/` 아래에 둡니다.
처음 clone한 환경에서는 아래 명령으로 hook 경로를 적용합니다.

```bash
git config core.hooksPath .githooks
```

Hook 역할:

- `commit-msg`: 커밋 메시지 타입, 이슈 번호 형식, 한글 설명을 검사합니다.

`pre-commit`과 `pre-push` hook은 기본으로 두지 않습니다. 백엔드는 commit message 형식만 로컬 hook으로 강제하고, 빌드와 테스트는 CI/CD와 릴리즈 검증에서 확인합니다.

`src/main/resources/application.yml`은 실제 비밀값이 아닌 환경 변수 placeholder를 담는 정상 추적 파일입니다. `src/test/resources/application-test.yml`의 test/fake 값도 테스트 fixture로 취급합니다. 실제 `.env`, 운영 profile yml, key material, service account 파일은 커밋하지 않습니다.

`--no-verify`는 개발자의 명시적 허락 없이 사용하지 않습니다. 허락을 받고 우회한 경우에도 건너뛴 검증과 이유를 작업 로그나 PR 설명에 남깁니다.

## Gitmoji 참고

Notion의 `git 컨벤션` 페이지에는 gitmoji 표가 있습니다.
커밋 메시지에 gitmoji를 사용하는 경우 아래 의미와 맞춥니다.

- `✨`: 새 기능
- `🐛`: 버그 수정
- `♻️`: 리팩토링
- `📝`: 문서 추가 또는 수정
- `✅`: 테스트 추가 또는 수정
- `⚡`: 성능 개선
- `🔥`: 코드 또는 파일 삭제
- `🚚`: 리소스 이동 또는 이름 변경
- `🔧`: 구성 파일 변경
- `⬆️` / `⬇️`: 종속성 업그레이드 또는 다운그레이드
