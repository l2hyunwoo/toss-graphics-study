# 용어집

가나다·알파벳 순이 아니라 처음 등장하는 장 순서로 묶었다.

## 1장 전체 지도

| 용어 | 뜻 | 장 |
|---|---|---|
| GPU | 같은 계산을 대량으로 동시에 하는 프로세서 | 1 |
| OpenGL ES (GL) | GPU에 그리기를 지시하는 표준 API. ES는 Embedded Systems | 1, 5 |
| EGL | GL과 OS(창, 화면, 스레드)를 연결하는 API | 1, 5 |
| Surface | OS가 앱에 주는 그림 대상. 실체는 BufferQueue | 1, 6 |
| SurfaceFlinger | 모든 레이어를 모아 한 화면으로 합성하는 Android 시스템 프로세스 | 1, 6 |

## 2장 파이프라인

| 용어 | 뜻 | 장 |
|---|---|---|
| 그래픽스 파이프라인 | 정점을 픽셀 색으로 바꾸는 GPU의 단계 묶음 | 2 |
| 프래그먼트 | 삼각형이 덮는 픽셀 하나에 대한 후보 값. 테스트를 통과해야 픽셀이 된다. | 2 |
| 래스터화(Rasterization) | 삼각형을 프래그먼트로 바꾸고 정점 출력값을 보간하는 단계 | 2, 4 |
| 클립 공간 / NDC | Vertex Shader 출력 좌표 / 그 값을 w로 나눈 −1~1 범위 좌표 | 2, 3 |
| 프레임버퍼 | 최종 픽셀 색이 쓰이는 버퍼 | 2 |
| 깊이 버퍼 | 픽셀마다 카메라와의 거리를 저장하는 버퍼. 겹친 물체 중 가까운 것을 남긴다. | 2 |
| early-Z | Fragment Shader 전에 깊이 테스트를 해서 가려질 프래그먼트의 실행을 건너뛰는 최적화 | 2 |

## 3장 정점 데이터

| 용어 | 뜻 | 장 |
|---|---|---|
| 정점(vertex) / 속성(attribute) | 꼭짓점 하나의 데이터 묶음 / 그 안의 위치·색 같은 값 | 3 |
| VBO (Vertex Buffer Object) | 정점 데이터를 담은 GPU 메모리 블록 | 3 |
| VAO (Vertex Array Object) | VBO를 어떻게 읽을지(위치·크기·간격)를 기록한 객체 | 3 |
| stride / offset | 정점 하나의 바이트 크기 / 정점 안에서 속성이 시작하는 위치 | 3 |
| `glViewport` | NDC를 Surface의 어느 픽셀 영역으로 옮길지 정한다. | 3 |
| `glClearColor` / `glClear` | 지울 색을 설정한다 / 그 색으로 실제로 지운다. | 3 |
| `GL_TRIANGLE_FAN` | 첫 정점과 연속한 두 정점으로 삼각형을 만드는 그리기 모드 | 3 |

## 4장 셰이더

| 용어 | 뜻 | 장 |
|---|---|---|
| 셰이더 / GLSL ES | GPU에서 실행되는 프로그램 / 그 언어 | 4 |
| Vertex Shader | 정점마다 실행되어 위치(`gl_Position`)를 정한다. | 4 |
| Fragment Shader | 프래그먼트마다 실행되어 색을 정한다. | 4 |
| uniform | 그리기 호출 동안 모든 정점·프래그먼트에 같은 값 | 4 |
| varying (`out`/`in`) | Vertex Shader가 출력해 래스터라이저가 보간한 뒤 Fragment Shader로 넘기는 값 | 4 |
| 보간 / `flat` | 세 정점 값을 위치에 따라 섞는 것 / 보간하지 않게 하는 한정자 | 4 |
| `precision` | `lowp`·`mediump`·`highp` 연산 정밀도 선언 | 4 |
| 프로그램 / 링크 | Vertex·Fragment Shader를 묶은 결과물 / 묶으면서 `out`·`in`을 대조하는 과정 | 4 |

## 5장 EGL과 GLSurfaceView

| 용어 | 뜻 | 장 |
|---|---|---|
| GL 컨텍스트 | GL 상태와 GPU 객체(프로그램, 버퍼 등)를 담는 그릇 | 5 |
| EGLSurface | Android `Surface`를 EGL이 그릴 대상으로 감싼 것 | 5 |
| current 컨텍스트 | `eglMakeCurrent`로 지금 스레드에 묶인 컨텍스트. GL 함수는 이것을 대상으로 한다. | 5 |
| `GLSurfaceView` | EGL 준비와 GL 전용 스레드를 대신 해 주는 `SurfaceView` | 5 |
| GL 스레드 | `GLSurfaceView`가 만든 렌더 스레드. `Renderer` 콜백이 여기서 실행된다. | 5 |
| `queueEvent` / `runOnUiThread` | 작업을 GL 스레드로 / 메인 스레드로 넘긴다. | 5 |
| 렌더 모드 | `CONTINUOUSLY`(계속 그림) / `WHEN_DIRTY`(요청할 때만 그림) | 5 |

## 6장 화면 출력

| 용어 | 뜻 | 장 |
|---|---|---|
| BufferQueue | 버퍼 몇 개를 생산자(앱)와 소비자(SurfaceFlinger)가 돌려 쓰는 FIFO 큐 | 6 |
| `eglSwapBuffers` | 다 그린 버퍼를 BufferQueue에 넣고 다음 버퍼를 준비한다. | 5, 6 |
| fence | GPU가 버퍼를 다 썼다는 신호 | 6 |
| VSYNC | 디스플레이가 다음 화면을 받을 준비가 됐다는 주기 신호 | 6 |
| 레이어 | SurfaceFlinger가 합성하는 Surface 하나 | 6 |
| HWC (Hardware Composer) | 레이어를 디스플레이 하드웨어에서 직접 겹치는 기능 | 6 |
| `DEVICE` / `CLIENT` 합성 | HWC가 직접 겹침 / SurfaceFlinger가 GPU로 먼저 합침 | 6 |
| tearing | 표시 중인 버퍼에 다음 프레임을 덮어써서 화면이 찢어져 보이는 현상 | 6 |

## 7장 아래층

| 용어 | 뜻 | 장 |
|---|---|---|
| JNI | Kotlin·Java에서 네이티브(C/C++) 함수를 부르는 다리 | 7 |
| Direct buffer | JVM 힙 밖의 네이티브 메모리 버퍼. JNI에서 복사 없이 넘길 수 있다. | 3, 7 |
| UMD / KMD | 사용자 공간 드라이버(`libGLESv2_adreno.so`) / 커널 드라이버(`/dev/kgsl-3d0`) | 7 |
| 명령 버퍼 | 드라이버가 GPU 명령을 쌓아 두었다가 한 번에 제출하는 버퍼 | 7 |
| draw call | `glDrawArrays` 같은 그리기 호출 하나. 호출마다 드라이버 작업 비용이 있다. | 7 |
| `/system` / `/vendor` | Android 공통 부분 / 칩·기기 제조사 전용 부분(GPU 드라이버 포함) | 7 |

## 8장 버전과 Compose

| 용어 | 뜻 | 장 |
|---|---|---|
| OpenGL ES 3.2 | Android에서 쓸 수 있는 OpenGL 최신 버전(API 24부터) | 8 |
| Vulkan | OpenGL ES의 다음 세대 저수준 그래픽스 API | 7, 8 |
| ANGLE | GL ES 호출을 Vulkan 등 다른 API로 번역하는 구현 계층 | 8 |
| `AndroidExternalSurface` | `SurfaceView` 기반 Compose 컴포저블. Surface만 준다. | 8 |
| `AndroidEmbeddedExternalSurface` | `TextureView` 기반 Compose 컴포저블. UI 안에 합성된다. | 8 |
