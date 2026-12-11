# BEATLAB 디자인 가이드

화면 시안 소스: `docs/design/*.dc.html` (시안 도구 전용 파일. 인라인 style 값을 읽어 참고. 시안 px = 앱 dp, 기준 폭 390×844)

## 색상
| 토큰 | 값 | 용도 |
|---|---|---|
| background | `#0E0F13` | 화면 바탕 |
| surface | `#181A21` | 카드, 패널, 버튼 바탕 |
| surfaceVariant | `#23262F` | 노브 트랙, 보조 버튼 |
| surfaceDim | `#121318` | 하단 탭, 오목한 영역 |
| outline | `#262932` / `#33363F` | 테두리 |
| onBackground | `#F2F3F5` | 기본 글자 |
| onSurfaceMuted | `#9AA0AE` | 보조 글자 |
| disabled | `#6B7080` | 비활성, 스텝 번호 |
| primary (라임) | `#C6F432` | 강조색, 켜진 스텝, 선택 상태 |
| onPrimary | `#0E0F13` | 라임 위 글자 |
| warning (주황) | `#FF6A3D` | 녹음, 뮤트, 미션 오답 |
| gold | `#FFC94D` | XP, 별, 보스 미션 |
| 트랙 색 | 라임 `#C6F432`, 주황 `#FF6A3D`, 하늘 `#7FD4FF`, 보라 `#B79CFF`, 금 `#FFC94D` | 악기 구분 점, 패드 |

스텝 칸: 꺼짐 `#1C1E25`, 박 첫 칸(4의 배수) `#262932`, 켜짐 primary, 재생 위치는 흰 테두리 2dp.

## 타이포
- 한글/본문: Noto Sans KR (400/500/700)
- 숫자·BPM·시간: Space Grotesk (500/700)
- 크기: 화면 제목 24–26, 섹션 제목 14 bold, 본문 13–15, 캡션 11–12, BPM 숫자 22 bold

## 모양·간격
- 모서리: 카드 16, 큰 버튼 16–18, 칩 22(완전 둥글게), 스텝 칸 8, 패드 14
- 화면 좌우 여백 16–20, 섹션 간격 14–22, 그리드 간격 4(스텝)·10(패드)
- 터치 영역 최소 44dp, 스텝 칸 높이 44
- 하단 탭 높이: 앱 메인 72(아이콘+라벨), 스튜디오 내부 64(라벨)

## 컴포넌트
- PrimaryButton(라임 채움), SecondaryButton(테두리), Chip, SegmentedControl(선택 시 라임 채움)
- StepCell, TrackLabel(선택 시 라임 테두리), Knob(원형 진행 + 가운데 값), Fader + LevelMeter
- Pad(누를 때 트랙색 채움 + 글로우), MissionNode(완료/진행 중/잠김/보스), CoachMark(스포트라이트 + 카드)
- 아이콘: 2dp 선 스타일(Lucide 계열), 이모지 사용 금지
