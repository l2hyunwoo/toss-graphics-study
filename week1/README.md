# 1주차: OpenGL ES로 삼각형과 원 그리기

<img src="docs/screenshot.png" width="260" align="right" />

Android 화면에 OpenGL ES 3.2로 삼각형과 원을 그린다. 이 작은 앱 하나로 다음을 이해하는 것이 목표다.

- Vertex Shader와 Fragment Shader를 직접 작성하고, 각 셰이더가 하는 일을 설명할 수 있다.
- 그래픽스 파이프라인의 단계를 순서대로 말할 수 있다.
- 코드 한 줄(`glDrawArrays`)이 GPU를 거쳐 화면의 빛이 되기까지의 경로를 설명할 수 있다.

## 먼저 실행해 보기

OpenGL ES 3.2를 지원하는 **실기기**가 필요하다. Android 에뮬레이터는 ES 3.0·3.1만 제공해서 그리지 못한다([8장](docs/08-versions-and-compose.md)).

```sh
./gradlew :week1:installDebug
```

화면 왼쪽 위에 기기의 GL 버전과 GPU 이름이 나오고, 삼각형과 원이 그려지면 성공이다.

## 읽는 순서

처음 공부한다면 순서대로 읽는다. 각 장은 "이 장에서 답할 질문"으로 시작하고 "정리"로 끝난다.
모든 설명은 이 앱의 실제 코드와 실기기에서 측정한 값을 예로 든다.

| 장 | 답하는 질문 |
|---|---|
| [1. 전체 지도](docs/01-big-picture.md) | 삼각형 하나가 화면에 뜨기까지 누가 무엇을 하는가? |
| [2. 그래픽스 파이프라인](docs/02-pipeline.md) | GPU는 정점을 받아 어떤 단계를 거쳐 픽셀을 만드는가? |
| [3. 정점 데이터](docs/03-vertex-data.md) | GPU에 무엇을 어떤 형식으로 넘기는가? 좌표는 어떻게 정하는가? |
| [4. 셰이더](docs/04-shaders.md) | Vertex Shader와 Fragment Shader는 각각 무엇을 하는가? |
| [5. EGL과 GLSurfaceView](docs/05-egl-and-glsurfaceview.md) | GL을 실행하려면 무엇을 준비해야 하는가? 어느 스레드에서 실행되는가? |
| [6. 화면에 나가기까지](docs/06-to-the-screen.md) | 다 그린 픽셀은 어떻게 화면에 표시되는가? |
| [7. GL 호출의 아래층](docs/07-under-the-gl-call.md) | `glDrawArrays`는 실제로 어디로 가는가? 호출 비용은 어떤가? |
| [8. 버전과 Compose](docs/08-versions-and-compose.md) | 왜 ES 3.2인가? Compose에서는 어떻게 쓰는가? |
| [9. 실습과 토론](docs/09-practice-and-discussion.md) | 직접 바꿔 볼 것, 스터디에서 이야기할 질문 |
| [용어집](docs/glossary.md) | 나온 용어를 한곳에서 찾아본다. |

## 코드 구성

| 파일 | 역할 | 관련 장 |
|---|---|---|
| [`basic.vert`](src/main/assets/shaders/basic.vert) | Vertex Shader | 4장 |
| [`basic.frag`](src/main/assets/shaders/basic.frag) | Fragment Shader | 4장 |
| [`Shapes.kt`](src/main/kotlin/io/github/l2hyunwoo/graphics/week1/Shapes.kt) | 정점 데이터 생성, VBO·VAO 업로드 | 3장 |
| [`Shaders.kt`](src/main/kotlin/io/github/l2hyunwoo/graphics/week1/Shaders.kt) | 셰이더 컴파일, 프로그램 링크 | 4장 |
| [`ShapeRenderer.kt`](src/main/kotlin/io/github/l2hyunwoo/graphics/week1/ShapeRenderer.kt) | 버전 확인, 유니폼 설정, 그리기 호출 | 4·5장 |
| [`MainActivity.kt`](src/main/kotlin/io/github/l2hyunwoo/graphics/week1/MainActivity.kt) | `GLSurfaceView` 생성, 생명주기 연결 | 5장 |

셰이더는 `assets`에 별도 파일로 두었다. 셰이더만 고치고 다시 실행해 결과를 비교하기 쉽게 하기 위해서다.

## 확인 수준

문서에서 **"직접 확인"** 으로 표시한 값은 2026-12-01에 Galaxy 실기기(Adreno 840, OpenGL ES 3.2)와 Android 에뮬레이터(API 36, Apple Silicon Mac)에서 측정한 결과다.
그 밖의 설명은 일반적인 OpenGL ES·Android 동작이며, 기기·버전에 따라 세부 값(버퍼 수, 기본 설정 등)이 다를 수 있다.
