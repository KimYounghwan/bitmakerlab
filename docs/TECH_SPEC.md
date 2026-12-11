# BEATLAB 기술 설계서

## 1. 아키텍처 개요
```
Compose UI ──▶ ViewModel(StateFlow) ──▶ Repository ──▶ Room / 파일
                    │
                    ▼
            AudioEngine (Kotlin 래퍼, JNI)
                    │  명령 큐(SPSC, lock-free)  ▲ 상태(atomic: 현재 스텝, 미터)
                    ▼                            │
            C++ Engine (Oboe 콜백 스레드)
```
- UI는 엔진 상태를 직접 쓰지 않고 **명령**(SetStep, SetBpm, Play, TriggerPad…)을 큐에 넣는다.
- 엔진은 현재 스텝·미터 값을 atomic으로 노출하고, UI는 프레임마다(Choreographer/`withFrameNanos`) 읽어 그린다.

## 2. 오디오 엔진 (core/audio/src/main/cpp)
- Oboe `AudioStream`: PerformanceMode::LowLatency, SharingMode::Exclusive(실패 시 Shared), 출력 float 스테레오, 기기 기본 샘플레이트
- 구성 요소
  - `SampleBank`: 디코딩된 PCM(float) 보관. 로딩은 백그라운드 스레드에서 하고 완성된 포인터를 atomic swap으로 교체
  - `Voice` / `VoicePool`: 고정 크기(예: 32) 미리 할당. 피치(재생 속도 보간), 엔벌로프(디케이), 벨로시티 게인
  - `Sequencer`: BPM·스윙·패턴을 받아 **샘플 단위 카운터**로 16분음표 경계를 계산, 콜백 버퍼 안의 정확한 오프셋에서 Voice 트리거. 스윙은 짝수 스텝을 지연
  - `Mixer`: 채널별 게인/팬/뮤트/솔로 → 인서트 이펙트 체인 → 마스터 → 리미터
  - `Effects`: Biquad EQ/필터, 컴프레서(사이드체인 입력 지원), 딜레이, 리버브(Freeverb 계열), 새츄레이션
  - `Metronome`, `Recorder`(마이크 입력 스트림 → 링버퍼 → 백그라운드 스레드에서 파일로)
- 오프라인 렌더: 같은 그래프를 실시간 스트림 없이 돌려 WAV 생성(내보내기·스템)
- 지연 보정: 패드 실시간 녹음 시 출력 지연(`calculateLatencyMillis`)만큼 보정 후 퀀타이즈
- 오디오 디바이스 변경(이어폰 연결 등) 시 스트림 재생성 처리

## 3. 데이터 모델 (core/model)
```kotlin
data class Project(id, name, bpm: Float, swing: Float, key: String?, kitId,
                   tracks: List<Track>, patterns: List<Pattern>, arrangement: List<Clip>,
                   createdAt, updatedAt)
data class Track(id, name, sampleId, volume, pan, pitch, decay, muted, solo, effects: List<EffectSlot>)
data class Pattern(id, name /* A 인트로 */, colorIndex, lengthSteps: Int /* 16,32 */,
                   steps: Map<TrackId, List<Step>>)
data class Step(index: Int, velocity: Float /* 0..1, 0 = off */, pitchOffset: Int = 0)
data class Clip(patternId, lane: Int, startBar: Int, lengthBars: Int)
data class EffectSlot(type: EffectType, enabled: Boolean, params: Map<String, Float>)
data class Sample(id, name, path, source /* KIT, RECORDED, IMPORTED */, trimStart, trimEnd, reversed, gainDb)

data class Mission(id, course: Course, order: Int, title, description, type: MissionType,
                   goal: MissionGoal, xp: Int, isBoss: Boolean, badgeId: String?)
data class MissionProgress(missionId, stars: Int, bestAccuracy, bestTimeSec, completedAt)
data class LearnerStats(totalXp, streakDays, lastActiveDate, tutorialDone: Boolean)
```
- Room 엔티티는 프로젝트 본문을 JSON 컬럼(kotlinx.serialization)으로 저장해도 됨. 미션 진행은 정규화 테이블
- 되돌리기: 프로젝트 상태 스냅샷 스택(최대 50) 또는 커맨드 패턴

## 4. 미션 엔진 (feature/learn)
- `assets/missions/{beginner,intermediate,advanced}.json`에서 정의 로드
- `MissionGoal` 종류: `PatternMatch(target)`, `ParamRange(param, min, max)`, `ActionDone(action)`, `Checklist(conditions)`
- `MissionEvaluator`가 시퀀서 상태 변화를 구독해 진행도(맞힌 칸/전체, 잘못 찍은 칸, 체크리스트) 계산 → 미션 화면에 실시간 반영
- 실수 횟수·힌트 사용 기록 → PRD §6 규칙으로 별 계산
- 미션 화면의 그리드는 시퀀서 그리드 컴포넌트를 재사용하고 "목표 칸 점선/오답 주황" 표시만 추가

## 5. 내보내기
- WAV(16/24-bit): 오프라인 렌더 결과를 직접 기록
- 압축 포맷: Android `MediaCodec` + `MediaMuxer`로 **AAC(.m4a)** 기본. MP3는 플랫폼 인코더가 없어 별도 인코더(LAME 등, LGPL) 필요 → 도입 여부를 결정 후 진행(CLAUDE.md 규칙 6)
- MIDI: 표준 MIDI 파일(SMF type 1) 직접 작성, 드럼은 GM 노트 번호 매핑
- 스템: 트랙별 오프라인 렌더 → ZIP
- 저장: MediaStore(Music/BEATLAB), 공유는 FileProvider + 공유 시트

## 6. 권한·플랫폼
- RECORD_AUDIO(녹음 시점에 요청), 알림 권한 불필요(MVP)
- 백그라운드 재생: MVP에서는 앱이 백그라운드로 가면 정지. 이후 미디어 포그라운드 서비스 검토

## 7. 테스트
- C++: GoogleTest로 시퀀서 타이밍(샘플 오프셋 정확도), 스윙 계산, 믹서 게인
- Kotlin: 미션 평가기, 별 계산, 레포지토리, 프로젝트 직렬화 왕복
- UI: Compose 테스트로 시퀀서 칸 토글, 튜토리얼 단계 진행, 미션 완료 흐름
- 실기기 체크: 탭 → 소리까지 지연 체감, 이어폰 전환, 10분 연속 재생 시 끊김 없음

## 8. 마일스톤과 완료 기준
| # | 범위 | 완료 기준 |
|---|---|---|
| M0 | 프로젝트 골격: 모듈 구조, Hilt, Navigation, 디자인 시스템(색·타이포·공통 버튼), CMake+Oboe 연결 | 빌드 통과, 빈 화면 5개 탭 이동, 엔진에서 테스트 톤 출력 |
| M1 | 오디오 엔진 코어: SampleBank, VoicePool, Sequencer, 메트로놈 | 기본 킷 로드, 16스텝 패턴이 BPM·스윙대로 정확히 재생(단위 테스트 포함) |
| M2 | 시퀀서 화면 + 프로젝트 저장 + 홈 | 시안 02·01과 같은 화면, 칸 토글/페이지/트랙 노브, 저장 후 재시작해도 복원, 되돌리기 |
| M3 | 튜토리얼 + 초급 코스(미션 엔진, 맵, 진행, 클리어) | 시안 06–09 흐름 동작, 별/XP/연속일 저장, 초급 6개 플레이 가능 |
| M4 | 드럼 패드 + 녹음 + 샘플 편집 | 멀티터치 패드, 퀀타이즈 녹음, 노트 반복, 트림/리버스, 마이크 녹음 |
| M5 | 믹서 + 이펙트 + 곡 구성 | 채널 스트립·미터, 이펙트 5종, 패턴 배치 재생 |
| M6 | 내보내기 + 중급/고급 코스 + 마감 | WAV/AAC/MIDI/스템, 공유, 중·고급 미션 12개, 접근성·성능 점검 |
