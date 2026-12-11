# BEATLAB — 안드로이드 비트메이커 앱

초보자도 미션을 깨며 비트 만들기를 배우는 안드로이드 비트메이커 앱.
스텝 시퀀서 · 드럼 패드 · 믹서 · 곡 구성 · 내보내기 + 튜토리얼과 초급/중급/고급 미션 코스.

## 먼저 읽을 문서
- `docs/PRD.md` — 기능, 화면별 요구사항, 미션 코스 내용, 게임화 규칙
- `docs/TECH_SPEC.md` — 아키텍처, 오디오 엔진, 데이터 모델, 마일스톤과 완료 기준
- `docs/DESIGN.md` — 색상·타이포·컴포넌트 토큰
- `docs/design/screens/*.png` — 화면 시안 이미지(390×844 기준, 2배 해상도). 눈으로 볼 기준 화면이다.
- `docs/design/*.dc.html` — 화면 시안 소스. 레이아웃·문구·색·크기의 기준이다.
  시안 도구 전용 파일이라 브라우저로 열어도 그대로 보이지 않는다. `<x-dc>`, `<sc-for>`, `{{값}}` 같은 문법은 무시하고
  인라인 style의 값(px = dp)과 문구, 그리고 아래 `<script>`의 예시 데이터·동작 로직을 읽어서 참고할 것.

## 기술 스택
- Kotlin, Jetpack Compose(Material 3 기반 커스텀 테마), 단일 Activity + Navigation Compose
- 오디오: C++ (NDK, CMake) + Google **Oboe**, JNI로 Kotlin과 연결
- 상태: ViewModel + Kotlin Coroutines/Flow. DI는 목표가 Hilt이지만 v0.1은 수동 컨테이너(`AppContainer`)를 쓴다
- 저장: 목표는 Room/DataStore. v0.1은 앱 내부 저장소의 JSON 파일(`files/projects/*.json`, `files/progress.json`)을 쓴다
- CI: `.github/workflows/android.yml`이 push마다 APK를 빌드해 GitHub Releases(`beatlab-v<버전>.apk`)에 올리고, 실패하면 로그를 `ci-logs` 브랜치에 올린다
- 릴리스 알림: 빌드가 끝나면 서명을 확인한 설치용 APK(`beatlab-v<버전>.apk`)를 항상 Google 드라이브의 BEATLAB 폴더(https://drive.google.com/drive/folders/1-KtSuuXQ6xhuqgcgIYqqrdywqSWZm2hk)에 올리고, 완료 메일(baroq8@gmail.com)에 드라이브 링크와 GitHub Releases APK 주소를 함께 적는다
- 서명: 모든 APK는 고정 키(SHA-256 cd3c44dc…8ce5)로 서명해 이전 버전 위에 업데이트되게 한다. CI는 `BEATLAB_KEYSTORE_B64` 시크릿에서 키를 복원하고, 없거나 서명이 다르면 빌드를 실패시킨다. versionCode는 릴리스마다 올린다
- 시안 먼저: 화면이 바뀌는 작업은 항상 시안(`docs/design/*.dc.html`과 `docs/design/screens/*.png`, 원본 디자인 캔버스)을 먼저 고친 뒤 코드를 바꾼다. 시안을 고치면 메일로 알린다
- minSdk 26, targetSdk 최신 안정 버전. 라이브러리는 최신 안정 버전 사용.

## 명령어
- 빌드: `./gradlew assembleDebug`
- 단위 테스트: `./gradlew test`
- 계측 테스트: `./gradlew connectedAndroidTest`
- 린트: `./gradlew lint ktlintCheck`

## 반드시 지킬 규칙
1. **오디오 콜백 스레드에서는** 메모리 할당, 락(mutex), 파일 I/O, 로그, JNI 호출 금지.
   UI → 엔진 통신은 lock-free 큐(SPSC ring buffer)나 atomic 값으로만 한다.
2. 시퀀서 타이밍은 **오디오 스레드에서 샘플 단위로** 계산한다. Kotlin 타이머/코루틴 delay로 박자를 만들지 않는다.
3. UI 문구는 모두 한국어, `strings.xml`에 둔다(하드코딩 금지). 시안의 문구를 그대로 쓴다.
4. 터치 영역 최소 44dp, 아이콘 버튼에는 contentDescription.
5. 마일스톤(`docs/TECH_SPEC.md` §8) 순서대로 작업하고, 각 마일스톤 끝에 빌드·테스트가 통과해야 다음으로 간다.
6. 큰 설계 변경이나 새 외부 라이브러리(특히 라이선스가 GPL/LGPL인 것) 추가 전에는 먼저 물어본다.
7. 기본 사운드킷은 저작권 문제 없는 직접 제작·CC0 샘플만 쓴다. 출처를 `app/src/main/assets/kits/LICENSES.md`에 적는다.

## 현재 코드 구조 (v0.1, 단일 :app 모듈)
```
app/src/main/cpp/                 Oboe 엔진: Synth(소리 합성), Renderer(시퀀서·보이스·믹서·이펙트), AudioEngine, jni_bridge
app/src/main/java/com/beatlab/app/
  audio/                          NativeEngine(JNI), EngineController, Exporter(WAV·MIDI·스템)
  data/                           ProjectRepository, MissionRepository, ProgressRepository
  model/                          Project, Pattern, Track, Mission, LearnerProgress
  studio/StudioViewModel.kt       시퀀서·패드·믹서·곡 구성·내보내기 상태
  learn/                          LearnViewModel, MissionEvaluator(순수 로직, 단위 테스트 있음)
  ui/                             theme, components, screens(홈·스튜디오 4탭·튜토리얼·배우기·미션·클리어)
app/src/main/assets/missions/missions.json   미션 18개 정의
```

## 폴더 구조(목표)
```
app/                      Compose UI, 네비게이션, ViewModel
core/audio/               JNI 래퍼(Kotlin) + src/main/cpp(Oboe 엔진)
core/data/                Room, 레포지토리, 파일 저장
core/model/               도메인 모델(순수 Kotlin)
core/designsystem/        색·타이포·공통 컴포넌트
feature/home|sequencer|pads|mixer|arrange|learn/
```
