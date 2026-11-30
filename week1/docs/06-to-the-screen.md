# 6. 화면에 나가기까지

**이 장에서 답할 질문**
- 픽셀 버퍼는 언제 채워지는가?
- "다 그린 버퍼를 화면으로 내보낸다"는 것은 어떤 과정인가?
- 버퍼가 여러 개면 프레임 순서가 섞이지 않는가?
- SurfaceFlinger는 무엇이고, 이 앱의 화면은 실제로 어떻게 합성되는가?

## Surface의 실체: BufferQueue

Surface의 실체는 **BufferQueue**다. 버퍼 몇 개(보통 3개)를 돌려 쓰는 큐이고, 앱이 **생산자**, SurfaceFlinger가 **소비자**다.
버퍼 하나에는 프레임 하나가 통째로 들어간다.

## 한 프레임이 화면에 나가는 과정

```mermaid
sequenceDiagram
    participant App as 앱 (GL 스레드)
    participant GPU
    participant BQ as BufferQueue
    participant SF as SurfaceFlinger

    App->>BQ: 1. dequeueBuffer — 빈 버퍼를 받는다
    App->>GPU: 2. glClear, glDrawArrays — 명령만 기록·제출
    Note over GPU: GPU가 나중에 이 버퍼에 픽셀을 쓴다 (비동기)
    App->>BQ: 3. eglSwapBuffers → queueBuffer (+ fence)
    Note over App: GPU 완료를 기다리지 않고 바로 다음 일을 한다
    SF->>BQ: 4. VSYNC 때 최신 버퍼를 가져온다
    Note over SF: fence 신호로 GPU가 다 그렸는지 확인
    SF->>SF: 5. 모든 레이어를 합성해 디스플레이로 보낸다
    SF-->>BQ: 6. 다음 버퍼가 표시되면 이 버퍼를 돌려준다(빈 버퍼)
```

- **버퍼는 언제 채워지나:** `onDrawFrame` 안에서가 아니다. 그 뒤 GPU가 명령 버퍼를 실행할 때 채워진다. 그래서 `onDrawFrame`이 반환됐다고 그림이 완성된 것은 아니다.
- **무엇이 넘어가나:** 버퍼 메모리는 프로세스 사이에 공유되는 메모리(gralloc 버퍼)다. 픽셀을 복사하지 않고 버퍼 핸들만 SurfaceFlinger에 넘긴다.
- **fence:** "GPU가 이 버퍼를 다 썼다"는 신호다. 덕분에 CPU와 GPU가 서로 기다리지 않고 겹쳐서 일할 수 있다.
- **VSYNC:** 디스플레이가 한 화면을 다 표시하고 다음 화면을 받을 준비가 됐다는 주기 신호다. 60Hz 화면이면 약 16.6ms마다 온다.

## 버퍼 순서는 섞이지 않는다

큐가 3개인 것이 아니라 **큐 하나에 버퍼 3개가 차례로 돌아가는 구조**다. 버퍼 하나는 다음 상태를 순서대로 돈다.

```
FREE ──dequeue──▶ DEQUEUED ──queue──▶ QUEUED ──acquire──▶ ACQUIRED ──release──▶ FREE
(빈 버퍼)          (앱이 그리는 중)      (표시 차례 대기)        (화면에 표시 중)
```

어느 순간을 잘라 보면 버퍼 3개가 각자 다른 역할을 한다.

```
버퍼 A: ACQUIRED  ← 프레임 N,   지금 화면에 보이는 중
버퍼 B: QUEUED    ← 프레임 N+1, 다음 VSYNC를 기다리는 중
버퍼 C: DEQUEUED  ← 프레임 N+2, 앱(GPU)이 그리는 중
```

순서가 지켜지는 이유는 세 가지다.

- **FIFO 큐다.** SurfaceFlinger는 큐에 들어온 순서대로 버퍼를 꺼낸다. 여러 개가 쌓여 있으면 오래된 프레임을 건너뛰고 최신 것을 쓸 수는 있지만, 순서를 뒤집지는 않는다.
- **GPU도 제출 순서대로 실행한다.** 같은 컨텍스트에서 제출한 명령은 차례대로 처리된다.
- **fence가 완료를 보장한다.** 앱은 GPU가 다 그리기 전에 버퍼를 큐에 넣지만, SurfaceFlinger는 fence 신호가 올 때까지 그 버퍼를 표시하지 않는다.

**왜 3개인가:**

| 버퍼 수 | 문제 |
|---|---|
| 1개 | 화면에 표시 중인 버퍼에 다음 프레임을 덮어써서 화면이 찢어진다(tearing). |
| 2개 | 그리기와 표시가 서로를 기다리는 일이 생긴다. |
| 3개 | "표시 / 대기 / 그리기"가 동시에 진행되어 잘 막히지 않는다. |

버퍼 수는 기기와 설정에 따라 다를 수 있다.

## SurfaceFlinger와 HWC

화면에는 이 앱만 있는 것이 아니다. 상태바, 내비게이션 바, 다른 시스템 UI도 함께 보인다. 각 요소는 자기 Surface(레이어)를 가지고, **SurfaceFlinger**가 이를 모아 한 화면으로 합성한다.

```mermaid
flowchart TB
    subgraph APP["이 앱 프로세스"]
        W["앱 창 Surface<br/>TextView 등 일반 View"]
        SV["SurfaceView Surface<br/>GL로 그린 삼각형·원"]
    end
    subgraph SYS["SystemUI 등"]
        SB["상태바 Surface"]
        NB["내비게이션 바 Surface"]
    end
    SF["SurfaceFlinger<br/>레이어의 위치·순서·투명도 관리<br/>VSYNC마다 최신 버퍼를 모아 합성 방법 결정"]
    HWC["HWC (Hardware Composer)<br/>가능하면 오버레이 평면으로 직접 겹친다"]
    D["디스플레이 패널"]

    W --> SF
    SV --> SF
    SB --> SF
    NB --> SF
    SF --> HWC --> D
```

**HWC**(Hardware Composer)는 디스플레이 하드웨어의 합성 기능이다. 합성 방식은 두 가지다.

| 방식 | 의미 | 비용 |
|---|---|---|
| `DEVICE` | HWC가 레이어를 오버레이 평면으로 직접 겹친다. | GPU를 쓰지 않는다. |
| `CLIENT` | SurfaceFlinger가 GPU로 레이어를 먼저 합친 뒤 HWC에 넘긴다. | GPU가 한 번 더 그린다. |

## 직접 확인: 이 앱의 실제 레이어

> **직접 확인:** 실기기(Adreno 840)에서 이 앱을 띄운 상태로 `adb shell dumpsys SurfaceFlinger`를 실행했다. 출력의 `HWC layers (top to bottom)` 표(순서·합성 방식)와 레이어 목록(픽셀 형식·영역)을 합쳐 정리하면 다음과 같다.

| Z | 레이어 이름 | 만든 쪽 | 픽셀 형식 | 화면 영역 | 합성 방식 |
|---|---|---|---|---|---|
| 16 | `VRI-...CocktailBarService` | 삼성 런처(엣지 패널 손잡이) | RGBA_8888 | 오른쪽 가장자리 80×342 | DEVICE |
| 15 | `VRI-StatusBar` | SystemUI | RGBA_8888 | 위쪽 1080×112 | DEVICE |
| 13 | `VRI-...week1.MainActivity` | 이 앱의 창(`TextView`) | RGBA_8888 | 전체 1080×2340 | DEVICE |
| 12 | `SurfaceView[...week1.MainActivity](BLAST)` | 이 앱의 `GLSurfaceView` | RGBx_8888 | 전체 1080×2340 | DEVICE |

내비게이션 바(`VRI-NavigationBar0`)는 화면 아래쪽 135픽셀 영역에 별도 레이어로 있다.

이름의 뜻은 다음과 같다.

- **VRI:** `ViewRootImpl`의 약자다. 일반 View 트리를 그리는 창 하나가 레이어 하나가 된다.
- **BLAST:** 앱 쪽에서 BufferQueue를 다루는 방식(`BLASTBufferQueue`)을 나타낸다.
- **RGBx_8888:** 알파 채널이 없는 형식이다. `SurfaceView`가 불투명하게 설정되어 투명도 정보를 버린다. 앱 창은 `TextView` 주변이 투명해야 하므로 RGBA_8888을 쓴다.

이 결과에서 다음을 확인할 수 있다.

1. **GL 화면은 앱 창과 별도 레이어다.** `SurfaceView` 레이어(Z 12)와 앱 창 레이어(Z 13)가 따로 등록되어 있다. `SurfaceView` 레이어 상세에는 `frame=2`가 찍혀 있었다. `RENDERMODE_WHEN_DIRTY`라서 GL로 거의 그리지 않았다는 뜻이다.
2. **GL 화면이 앱 창 아래에 있다.** `SurfaceView`의 기본 위치는 앱 창 뒤다. 앱 창이 그 영역을 투명하게 비워 두어서 뒤의 GL 화면이 보인다. 그래서 GL 버전 글자가 GL 화면 위에 겹쳐 보인다. `SurfaceView` 바로 아래에는 `Background for ... SurfaceView`라는 검은색 단색 레이어도 있었다.
3. **GPU 합성이 없었다.** 모든 레이어의 `Comp Type`이 `DEVICE`였고 `usesClientComposition=false`였다. 디스플레이 하드웨어가 레이어를 직접 겹쳤다는 뜻이다. `SurfaceView` 계열이 효율적이라고 하는 이유다([8장](08-versions-and-compose.md)의 Compose 비교 참고).

스터디에서 재현하는 방법:

```sh
# 앱을 화면에 띄운 상태에서(화면 켜짐) 실행한다
adb shell dumpsys SurfaceFlinger > sf.txt
grep -n "HWC layers" -A 20 sf.txt    # 레이어 순서와 합성 방식(Comp Type)
grep -n "SurfaceView\[" sf.txt       # 이 앱의 GL 레이어
```

화면이 꺼져 있으면 앱 창 레이어가 숨김 상태가 되어 `SurfaceView` 레이어가 보이지 않는다.

## 정리

- Surface는 버퍼 몇 개가 도는 BufferQueue다. 앱이 그려서 넣고, SurfaceFlinger가 꺼내 표시한다.
- 버퍼는 `onDrawFrame` 이후 GPU가 실행할 때 채워진다. fence가 완료를 알리고, 순서는 FIFO로 지켜진다.
- SurfaceFlinger는 모든 레이어를 모으고, HWC가 가능하면 GPU 없이 직접 겹친다. 이 앱도 실제로 그렇게 합성되었다.
