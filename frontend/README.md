# frontend

API를 화면에서 직접 눌러 보며 시연하고 테스트하는 웹 프론트엔드입니다. 백엔드 빌드와 분리된 별도 프로젝트이며 운영 배포 대상이 아닙니다.

- 스택: React, Vite, TypeScript, React Router, TanStack Query, CSS Modules
- 데스크톱 전용(1440px 고정)
- API 기준: [docs/api-spec.md](../docs/api-spec.md)

## 실행 방법

준비물은 Node.js 20.19 이상(또는 22.12 이상)과 `http://localhost:8080`에 떠 있는 백엔드입니다. 백엔드 실행은 [루트 README](../README.md)를 참고합니다.

```bash
cd frontend
npm install
npm run dev
```

브라우저에서 `http://localhost:5173`을 엽니다.

## 백엔드 연결

개발 서버가 `/api`, `/oauth2`, `/login/oauth2` 요청을 `http://localhost:8080`으로 넘겨 줍니다. 브라우저 입장에서는 같은 주소라서 백엔드에 CORS 설정이 필요 없습니다.

백엔드를 다른 주소로 띄웠다면 실행할 때 지정합니다.

```bash
BACKEND_URL=http://localhost:9090 npm run dev
```

## 시드 계정 빠른 로그인 (선택)

로그인 화면에서 시드 계정을 눌러 바로 로그인하려면 공통 비밀번호를 넣어 둡니다. `.env.local`은 git에 올라가지 않습니다.

```bash
cp .env.example .env.local
# .env.local 의 VITE_SEED_PASSWORD 에 시드 계정 비밀번호 입력
```

값을 바꾼 뒤에는 개발 서버를 다시 실행합니다.

## 알아 둘 점

- 화면 아래의 개발 도구 바(토큰 남은 시간, 최근 API 호출)는 `npm run dev`로 띄웠을 때만 보입니다.
- Access 토큰은 메모리에만 두고, 새로고침하면 `POST /api/auth/reissue`로 다시 받습니다.
- 소셜 로그인 버튼은 아직 연결되지 않았습니다. 후속 이슈에서 다룹니다.
- 객실 등록·수정·삭제(8.1~8.3)처럼 백엔드에 아직 없는 API는 화면에서 요청하면 실패 응답이 그대로 표시됩니다.

## 점검

```bash
npm run build   # 타입 검사 + 빌드
npm run lint
```
