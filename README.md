# BEATLAB (bitmakerlab)

초보자도 미션을 깨며 비트 만들기를 배우는 안드로이드 비트메이커 앱.

- 스텝 시퀀서 · 드럼 패드 · 믹서 · 곡 구성 · 내보내기
- 사용법 튜토리얼 + 초급 / 중급 / 고급 미션 코스

## 앱 내려받기
[최신 APK (GitHub Releases)](https://github.com/KimYounghwan/bitmakerlab/releases/latest) — 휴대폰에서 받아 설치하세요. 처음 설치할 때 "출처를 알 수 없는 앱" 설치 허용이 필요할 수 있습니다. (Android 8.0 이상)

## v0.1에 들어간 기능
- **스텝 시퀀서**: 6트랙 × 16스텝, 패턴 A·B·C, 탭으로 켜기·길게 눌러 세기 조절, 트랙별 볼륨·피치·디케이, 스윙, BPM, 메트로놈, 되돌리기/다시 하기
- **드럼 패드**: 4×4 멀티터치, 뱅크 A–D(음 높이 변형), 노트 반복, 퀀타이즈 녹음(출력 지연 보정), 16 레벨, 샘플 자르기·리버스·게인
- **믹서**: 채널 페이더와 레벨 미터, 뮤트·솔로·팬, 저역 컷 EQ·리버브·새츄레이션, 마스터 컴프레서·볼륨
- **곡 구성·내보내기**: 16마디 타임라인, 곡 재생, WAV·MIDI·트랙별 스템(ZIP) 내보내기, 공유
- **도구 가이드**: 스텝 시퀀서(10단계)·드럼 패드(9단계)를 실제 화면에서 따라 하며 배우는 가이드. 단계마다 해볼 일이 있고 해내면 바로 체크돼요
- **내 소리**: 휴대폰의 WAV·MP3·M4A·OGG·FLAC 파일(10초까지)을 가져와 패드에 넣기. 패드를 길게 누르면 다른 기본 소리나 내 소리로 바꿀 수 있어요. 사운드 탭에 샘플 사이트(Freesound·BandLab·Splice·Loopcloud·r/Drumkits) 링크와 사용 조건
- **배우기**: 첫 실행 튜토리얼(코치마크 4단계), 초급·중급·고급 미션 18개(보스 미션·배지), 별·XP·연속 학습일
- **오디오 엔진**: C++ + Oboe, 오디오 스레드에서 샘플 단위 타이밍, 락·할당 없는 콜백. 소리 16종은 엔진이 직접 합성(외부 샘플 없음)

### 아직 없는 것
마이크 녹음, 샘플 찹, MP3/AAC 내보내기, 백그라운드 재생, Hilt·Room 전환

## 직접 빌드하기
Android Studio(또는 JDK 17 + Android SDK/NDK)에서 `./gradlew assembleDebug`. 단위 테스트는 `./gradlew testDebugUnitTest`.

## 화면 시안
![화면 시안 전체](docs/design/screens/00-overview.png)

| 01 홈 | 02 스텝 시퀀서 | 03 드럼 패드 |
|---|---|---|
| <img src="docs/design/screens/01-home.png" width="240"> | <img src="docs/design/screens/02-sequencer.png" width="240"> | <img src="docs/design/screens/03-pads.png" width="240"> |
| **04 믹서 · 이펙트** | **05 곡 구성 · 내보내기** | **06 사용법 튜토리얼** |
| <img src="docs/design/screens/04-mixer.png" width="240"> | <img src="docs/design/screens/05-arrange-export.png" width="240"> | <img src="docs/design/screens/06-tutorial.png" width="240"> |
| **07 미션 코스 맵** | **08 미션 진행** | **09 미션 클리어** |
| <img src="docs/design/screens/07-course-map.png" width="240"> | <img src="docs/design/screens/08-mission.png" width="240"> | <img src="docs/design/screens/09-mission-clear.png" width="240"> |
| **10 스텝 시퀀서 가이드** | **11 드럼 패드 가이드** | **12 패드에 소리 넣기** |
| <img src="docs/design/screens/10-sequencer-guide.png" width="240"> | <img src="docs/design/screens/11-pads-guide.png" width="240"> | <img src="docs/design/screens/12-pad-sound.png" width="240"> |
| **13 사운드 · 내 소리 · 샘플 구하기** | | |
| <img src="docs/design/screens/13-sounds.png" width="240"> | | |

## 문서
- [CLAUDE.md](CLAUDE.md) — 개발 규칙과 기술 스택 (Claude Code가 자동으로 읽음)
- [docs/PRD.md](docs/PRD.md) — 기획서
- [docs/TECH_SPEC.md](docs/TECH_SPEC.md) — 기술 설계서와 마일스톤
- [docs/DESIGN.md](docs/DESIGN.md) — 디자인 가이드
- [docs/design/](docs/design/) — 화면 시안 소스
- [KICKOFF_PROMPT.md](KICKOFF_PROMPT.md) — Claude Code 첫 지시문

## 기술 스택
Kotlin · Jetpack Compose · C++(NDK) + Oboe · Room · Hilt
