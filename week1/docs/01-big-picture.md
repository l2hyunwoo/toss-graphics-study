# 1. 전체 지도

**이 장에서 답할 질문:** 삼각형 하나가 화면에 뜨기까지 누가 무엇을 하는가?

세부로 들어가기 전에 전체 경로를 한 번 본다. 나머지 장은 이 지도의 한 구간을 확대한 것이다.

## 한 프레임의 여행

```mermaid
flowchart TB
    subgraph APP["앱 프로세스"]
        K["Kotlin 코드<br/>GLES30.glDrawArrays(...)"]
        GSV["GLSurfaceView<br/>EGL 준비 · GL 스레드"]
    end
    subgraph DRV["GPU 드라이버"]
        UMD["사용자 공간 드라이버<br/>libGLESv2_adreno.so"]
        KMD["커널 드라이버<br/>/dev/kgsl-3d0"]
    end
    GPU["GPU<br/>그래픽스 파이프라인 실행<br/>Vertex Shader → 래스터화 → Fragment Shader"]
    BQ["BufferQueue<br/>다 그린 픽셀 버퍼"]
    SF["SurfaceFlinger<br/>모든 앱·시스템 UI 레이어를 모은다"]
    HWC["HWC · 디스플레이<br/>레이어를 겹쳐 패널에 표시"]

    K --> UMD --> KMD --> GPU --> BQ --> SF --> HWC
    GSV -. "컨텍스트·서피스 준비" .-> K
```

| 구간 | 하는 일 | 자세히 |
|---|---|---|
| Kotlin 코드 | 정점 데이터와 셰이더를 준비하고 "그려라"를 호출한다. | 3·4장 |
| GLSurfaceView | GL을 실행할 환경(컨텍스트, 서피스, 전용 스레드)을 만든다. | 5장 |
| GPU 드라이버 | GL 호출을 GPU가 이해하는 명령으로 바꿔 제출한다. | 7장 |
| GPU | 그래픽스 파이프라인을 실행해 버퍼에 픽셀을 쓴다. | 2장 |
| BufferQueue → SurfaceFlinger → HWC | 다 그린 버퍼를 다른 화면 요소와 겹쳐 디스플레이에 내보낸다. | 6장 |

## 먼저 알아 둘 용어 여섯 개

| 용어 | 한 줄 설명 |
|---|---|
| **GPU** | 같은 계산을 대량으로 동시에 하는 프로세서. 정점 수천 개, 픽셀 수백만 개를 병렬로 처리한다. |
| **OpenGL ES (GL)** | GPU에 "무엇을 어떻게 그릴지" 지시하는 표준 API. `gl`로 시작하는 함수 묶음이다. ES는 Embedded Systems(모바일·임베디드용)라는 뜻이다. |
| **셰이더** | GPU에서 실행되는 작은 프로그램. GLSL ES 언어로 쓴다. |
| **EGL** | GL과 OS(창, 화면, 스레드)를 연결하는 API. GL은 OS를 모르기 때문에 필요하다. |
| **Surface** | 그림이 그려질 픽셀 버퍼의 묶음. OS가 앱에 준다. |
| **SurfaceFlinger** | 모든 앱과 시스템 UI의 Surface를 모아 한 화면으로 합성하는 Android 시스템 프로세스. |

## 정리

- 앱은 GL 함수로 GPU에 그리기를 지시하고, GPU는 파이프라인을 실행해 버퍼에 픽셀을 쓴다.
- GL은 화면을 모른다. 화면과의 연결은 EGL이, 화면 합성은 SurfaceFlinger가 맡는다.
- 이 앱에서는 `GLSurfaceView`가 EGL 준비를 대신 해 주므로, 우리가 쓴 코드는 GL과 셰이더뿐이다.
