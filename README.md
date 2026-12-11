# BEATLAB (bitmakerlab)

초보자도 미션을 깨며 비트 만들기를 배우는 안드로이드 비트메이커 앱.

- 스텝 시퀀서 · 드럼 패드 · 믹서 · 곡 구성 · 내보내기
- 사용법 튜토리얼 + 초급 / 중급 / 고급 미션 코스

## 화면 시안
![화면 시안 전체](docs/design/screens/00-overview.png)

| 01 홈 | 02 스텝 시퀀서 | 03 드럼 패드 |
|---|---|---|
| <img src="docs/design/screens/01-home.png" width="240"> | <img src="docs/design/screens/02-sequencer.png" width="240"> | <img src="docs/design/screens/03-pads.png" width="240"> |
| **04 믹서 · 이펙트** | **05 곡 구성 · 내보내기** | **06 사용법 튜토리얼** |
| <img src="docs/design/screens/04-mixer.png" width="240"> | <img src="docs/design/screens/05-arrange-export.png" width="240"> | <img src="docs/design/screens/06-tutorial.png" width="240"> |
| **07 미션 코스 맵** | **08 미션 진행** | **09 미션 클리어** |
| <img src="docs/design/screens/07-course-map.png" width="240"> | <img src="docs/design/screens/08-mission.png" width="240"> | <img src="docs/design/screens/09-mission-clear.png" width="240"> |

## 문서
- [CLAUDE.md](CLAUDE.md) — 개발 규칙과 기술 스택 (Claude Code가 자동으로 읽음)
- [docs/PRD.md](docs/PRD.md) — 기획서
- [docs/TECH_SPEC.md](docs/TECH_SPEC.md) — 기술 설계서와 마일스톤
- [docs/DESIGN.md](docs/DESIGN.md) — 디자인 가이드
- [docs/design/](docs/design/) — 화면 시안 소스
- [KICKOFF_PROMPT.md](KICKOFF_PROMPT.md) — Claude Code 첫 지시문

## 기술 스택
Kotlin · Jetpack Compose · C++(NDK) + Oboe · Room · Hilt
