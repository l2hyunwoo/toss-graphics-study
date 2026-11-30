# 1주차: OpenGL ES로 삼각형과 원 그리기

<img src="docs/screenshot.png" width="280" align="right" />

## 목표

- Vertex Shader와 Fragment Shader를 직접 작성한다.
- 각 셰이더가 파이프라인의 어느 단계에서 무엇을 하는지 이해한다.
- 그래픽스 파이프라인 전체 흐름을 코드와 연결해 이해한다.

## 사용한 버전

Android에서 쓸 수 있는 OpenGL 최신 버전은 **OpenGL ES 3.2**(Android 7.0, API 24부터)다.
데스크톱 OpenGL 4.x는 Android에서 쓸 수 없다. 이후의 그래픽스 API는 OpenGL이 아니라 Vulkan이다.

셰이더는 `#version 320 es`로 고정했고, 매니페스트에 `glEsVersion="0x00030002"`를 선언했다.

- `setEGLContextClientVersion(3)`은 ES 3.x 컨텍스트를 요청한다. 드라이버는 지원하는 가장 높은 3.x 버전을 준다.
- 컨텍스트가 3.0·3.1이면 `320 es` 셰이더는 `unsupported shader version` 오류로 컴파일되지 않는다. 이때 앱은 그리지 않고 화면에 "OpenGL ES 3.2 is not supported"를 표시한다.
- 화면 왼쪽 위에 실제 GL 버전과 GPU 이름을 표시한다.

**에뮬레이터 주의:** Apple Silicon Mac의 Android 에뮬레이터(API 36)는 `-gpu host`에서 ES 3.0, `-gpu swiftshader_indirect`에서 ES 3.1을 제공한다. 두 경우 모두 3.2가 아니므로 이 앱은 **실기기**에서 실행해야 한다.
오른쪽 스크린샷은 버전을 고정하기 전 `300 es`로 에뮬레이터에서 찍은 것이며, 셰이더 내용은 같다.

## 파일 구성

| 파일 | 역할 |
|---|---|
| [`assets/shaders/basic.vert`](src/main/assets/shaders/basic.vert) | Vertex Shader |
| [`assets/shaders/basic.frag`](src/main/assets/shaders/basic.frag) | Fragment Shader |
| [`Shapes.kt`](src/main/kotlin/io/github/l2hyunwoo/graphics/week1/Shapes.kt) | 정점 데이터 생성, VBO·VAO 업로드 |
| [`Shaders.kt`](src/main/kotlin/io/github/l2hyunwoo/graphics/week1/Shaders.kt) | 셰이더 컴파일, 프로그램 링크 |
| [`ShapeRenderer.kt`](src/main/kotlin/io/github/l2hyunwoo/graphics/week1/ShapeRenderer.kt) | 버전 선택, 유니폼 설정, 그리기 호출 |
| [`MainActivity.kt`](src/main/kotlin/io/github/l2hyunwoo/graphics/week1/MainActivity.kt) | `GLSurfaceView` 생성 |

셰이더는 `assets`에 별도 파일로 두었다. 셰이더 코드만 고치고 다시 실행해 결과를 비교하기 쉽게 하기 위해서다.

## 그래픽스 파이프라인

GPU는 "정점 목록"을 받아 "화면의 픽셀 색"을 만든다. 이 변환 과정을 단계로 나눈 것이 그래픽스 파이프라인이다.
OpenGL ES 3.x 기준으로 단계는 다음과 같다. **굵게** 표시한 단계는 개발자가 셰이더로 직접 프로그래밍한다. 나머지는 GPU가 고정된 방식으로 처리하며 개발자는 설정값만 바꾼다.

```mermaid
flowchart LR
    A["정점 데이터<br/>(VBO, VAO)"] --> B["Vertex Fetch"]
    B --> C["<b>Vertex Shader</b><br/>정점마다 1회"]
    C --> D["Primitive Assembly<br/>+ Clipping"]
    D --> E["Rasterization<br/>삼각형 → 프래그먼트"]
    E --> F["<b>Fragment Shader</b><br/>프래그먼트마다 1회"]
    F --> G["Per-Fragment 연산<br/>테스트·블렌딩"]
    G --> H["Framebuffer<br/>(화면)"]
```

| 단계 | 하는 일 | 이 코드에서 대응하는 부분 |
|---|---|---|
| 정점 데이터 준비 | 정점 속성(위치·색)을 GPU 메모리에 올린다. | `Shapes.upload()`의 `glBufferData` |
| Vertex Fetch | VAO에 기록된 형식대로 버퍼에서 정점 하나의 속성을 읽는다. | `glVertexAttribPointer`(stride 20바이트, offset 0·8) |
| **Vertex Shader** | 정점 하나의 위치를 클립 공간 좌표 `gl_Position`으로 변환하고, 다음 단계로 넘길 값을 출력한다. | `basic.vert` |
| Primitive Assembly | 정점을 그리기 모드에 따라 삼각형으로 묶는다. | `GL_TRIANGLES`, `GL_TRIANGLE_FAN` |
| Clipping·Perspective Divide | 화면 밖 부분을 잘라내고 `xyz / w`로 NDC(−1~1)를 구한다. | `w = 1.0`이므로 클립 좌표 = NDC |
| Viewport Transform | NDC를 픽셀 좌표로 바꾼다. | `glViewport(0, 0, width, height)` |
| Rasterization | 삼각형이 덮는 픽셀마다 프래그먼트를 만들고, 정점 셰이더 출력값을 보간한다. | `vColor` 보간(그라데이션의 원인) |
| **Fragment Shader** | 프래그먼트 하나의 최종 색을 계산한다. | `basic.frag` |
| Per-Fragment Operations | 깊이·스텐실 테스트, 블렌딩 후 프레임버퍼에 쓴다. | 이번 주는 모두 비활성(기본값) |

`onDrawFrame`의 `glDrawArrays` 호출 한 번이 이 파이프라인을 한 번 실행한다. 이 앱은 프레임마다 두 번(삼각형, 원) 호출한다.

## Vertex Shader

```glsl
layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec3 aColor;
uniform vec2 uScale;
out vec3 vColor;

void main() {
    vColor = aColor;
    gl_Position = vec4(aPosition * uScale, 0.0, 1.0);
}
```

- **정점마다 한 번** 실행된다. 삼각형은 3번, 원(정점 66개)은 66번 실행된다.
- 입력은 세 종류다.
  - `in`(attribute): 정점마다 다른 값. `location` 번호가 `glVertexAttribPointer`의 첫 인자와 같아야 한다.
  - `uniform`: 한 번의 그리기 호출 동안 모든 정점에 같은 값. CPU에서 `glUniform*`으로 설정한다.
  - 내장 변수: `gl_VertexID` 등.
- 필수 출력은 `gl_Position`(클립 공간 좌표, `vec4`) 하나다. 이 값이 없으면 GPU는 정점 위치를 알 수 없다.
- `out` 변수는 래스터라이저로 전달되어 보간된다.

### `uScale`이 필요한 이유

NDC는 x, y 모두 −1~1이지만 화면은 정사각형이 아니다. 1080×2400 화면에서 x축 1단위는 540픽셀, y축 1단위는 1200픽셀이다.
보정 없이 반지름 0.45인 원을 그리면 세로로 긴 타원이 된다. `uScale`은 긴 축을 화면 비율만큼 줄여 두 축의 픽셀 크기를 맞춘다.
다음 주차에서 다룰 투영 행렬(projection matrix)이 이 역할을 일반화한 것이다.

## Fragment Shader

```glsl
precision mediump float;
in vec3 vColor;
out vec4 fragColor;

void main() {
    fragColor = vec4(vColor, 1.0);
}
```

- **프래그먼트마다 한 번** 실행된다. 프래그먼트는 "삼각형이 덮는 픽셀 하나에 대한 후보 값"이다. 이 화면에서는 수십만 번 실행된다.
- 입력 `vColor`는 정점 셰이더의 `out vec3 vColor`와 이름·타입이 같아야 링크된다.
- 이 값은 정점 셰이더 출력 그대로가 아니라, 세 정점 값을 픽셀 위치에 따라 섞은 값(무게중심 좌표 보간)이다.
  삼각형 꼭짓점은 빨강·초록·파랑뿐인데 내부가 그라데이션인 이유다.
- GLSL ES의 프래그먼트 셰이더에는 `float` 기본 정밀도가 없다. `precision` 선언을 빼면 컴파일 오류가 난다.
- 출력 `fragColor`는 RGBA이며 각 성분은 0~1이다.

## 원을 그리는 방법

GPU는 점·선·삼각형만 그린다. 원은 삼각형 여러 개로 근사한다.

- `GL_TRIANGLE_FAN`: 첫 정점(중심)과 연속한 두 정점으로 삼각형을 만든다. 정점 N+2개로 삼각형 N개를 그린다.
- 마지막에 첫 테두리 정점을 한 번 더 넣어야 원이 닫힌다(`CIRCLE_COUNT = 1 + 64 + 1`).
- 중심을 흰색, 테두리를 색상환으로 두면 보간 결과가 색상환 그라데이션이 된다.

`CIRCLE_SEGMENTS`를 6으로 줄이면 육각형이 된다. 원이 실제로는 다각형이라는 것을 확인할 수 있다.

## 실습 과제

1. `basic.frag`에서 `fragColor = vec4(1.0 - vColor, 1.0);`로 바꿔 색을 반전한다. 프래그먼트마다 실행된다는 것을 확인한다.
2. `basic.frag`에 `out` 변수를 빼거나 `precision`을 빼고 실행해 컴파일 오류 로그(`Shader compile failed`)를 확인한다.
3. `basic.vert`의 `uScale` 곱셈을 빼고 원이 타원이 되는 것을 확인한다.
4. `Shapes.kt`의 `CIRCLE_SEGMENTS`를 6, 12, 64로 바꿔 비교한다.
5. 기하 대신 프래그먼트 셰이더로 원 그리기: 사각형 하나를 그리고 중심과의 거리가 반지름보다 크면 `discard`한다. 두 방식의 차이(정점 수, 가장자리 품질)를 비교한다.
6. `uniform float uTime`을 추가하고 `RENDERMODE_CONTINUOUSLY`로 바꿔 삼각형을 회전시킨다.

## 토론 (60분)

각자 실행한 결과를 바탕으로 이야기한다. 답은 먼저 말해 본 뒤에 펼친다.

| 시간 | 주제 |
|---|---|
| 0–10분 | 결과 공유: 각자 기기의 GL 버전·GPU 이름, 실습 과제에서 바꿔 본 것 |
| 10–25분 | 그래픽스 파이프라인 (Q1–Q3) |
| 25–45분 | 셰이더 (Q4–Q7) |
| 45–55분 | 버전과 플랫폼 (Q8–Q10) |
| 55–60분 | 다음 주 주제 정하기 |

### 그래픽스 파이프라인

**Q1.** `glDrawArrays` 한 번이 호출된 뒤 GPU에서 일어나는 일을 순서대로 설명해 보자. 각 단계의 입력과 출력은 무엇인가?

<details><summary>짧은 답</summary>

정점 데이터 → Vertex Shader(클립 좌표) → 삼각형 조립·클리핑 → `xyz / w`로 NDC → Viewport 변환(픽셀 좌표) → 래스터화(프래그먼트 + 보간 값) → Fragment Shader(색) → 테스트·블렌딩 → 프레임버퍼.
</details>

**Q2.** 이 화면에서 Vertex Shader와 Fragment Shader는 각각 몇 번 실행되는가? 셰이더 비용을 줄일 때 어느 쪽을 먼저 보아야 하는가?

<details><summary>짧은 답</summary>

Vertex Shader는 3 + 66 = 69번이다. Fragment Shader는 두 도형이 덮는 픽셀 수만큼, 1080×2400 화면에서 수십만 번이다.
모바일은 해상도가 높고 메모리 대역폭이 작아서 프래그먼트 쪽 비용(fill rate)이 병목이 되기 쉽다.
</details>

**Q3.** 래스터화와 블렌딩은 왜 셰이더로 프로그래밍하지 않고 고정 단계로 두는가?

<details><summary>짧은 답</summary>

모든 렌더링에 똑같이 필요하고, 전용 하드웨어로 처리하면 훨씬 빠르다. 개발자는 설정값(`glBlendFunc`, `glDepthFunc` 등)만 바꾼다.
</details>

### 셰이더

**Q4.** 삼각형 꼭짓점은 빨강·초록·파랑뿐인데 내부의 그라데이션은 누가 만드는가? `vColor`에 `flat`을 붙이면 어떻게 되는가?

<details><summary>짧은 답</summary>

래스터라이저가 세 정점의 `out` 값을 무게중심 좌표로 보간한다. Fragment Shader는 보간된 값을 받을 뿐이다.
`flat out vec3 vColor;`/`flat in vec3 vColor;`로 바꾸면 보간하지 않고 한 정점(provoking vertex, 기본은 마지막 정점)의 값을 그대로 쓴다. 직접 바꿔 보자.
</details>

**Q5.** attribute(`in`), `uniform`, 셰이더 사이의 `out`/`in`은 각각 언제 쓰는가? `uScale`을 정점 속성으로 넣으면 무엇이 달라지는가?

<details><summary>짧은 답</summary>

정점마다 다른 값은 attribute, 그리기 호출 전체에 같은 값은 uniform, 정점에서 프래그먼트로 넘기며 보간할 값은 `out`/`in`이다.
`uScale`을 attribute로 넣으면 동작은 같지만 모든 정점에 같은 값을 중복 저장하고, 화면 회전 때마다 버퍼를 다시 올려야 한다.
</details>

**Q6.** 원을 그리는 두 방법을 비교해 보자. (A) 이번 코드처럼 `GL_TRIANGLE_FAN`으로 다각형 근사, (B) 사각형을 그리고 Fragment Shader에서 원 밖을 `discard`.

<details><summary>짧은 답</summary>

A는 정점이 많고 가장자리가 각질 수 있지만 Fragment Shader가 단순하다.
B는 정점 4개로 충분하고 거리 값으로 가장자리를 부드럽게(안티에일리어싱) 만들 수 있다. 대신 사각형 전체에서 Fragment Shader가 실행되고, `discard`는 일부 GPU에서 이른 깊이 테스트(early-Z) 최적화를 막는다.
</details>

**Q7.** `precision mediump float;`는 왜 필요한가? `highp`로 바꾸면 무엇이 달라지는가?

<details><summary>짧은 답</summary>

GLSL ES의 Fragment Shader에는 `float` 기본 정밀도가 없어서 선언이 필요하다. 모바일 GPU는 낮은 정밀도로 연산하면 더 빠르고 전력을 덜 쓸 수 있다.
색 계산은 `mediump`로 충분하다. 큰 좌표나 시간 값처럼 범위가 넓은 값은 `highp`가 필요하다.
</details>

### 버전과 플랫폼

**Q8.** 이번 코드는 ES 3.2에서 새로 생긴 기능을 쓰는가? 그렇다면 `320 es`로 고정해서 얻는 것과 잃는 것은 무엇인가?

<details><summary>짧은 답</summary>

쓰지 않는다. ES 3.2는 Geometry Shader, Tessellation Shader, ASTC 텍스처 등을 추가했지만 이 셰이더는 `300 es`에서도 똑같이 동작한다.
얻는 것은 이후 주차에서 3.2 기능을 바로 쓸 수 있다는 점이고, 잃는 것은 에뮬레이터와 3.2 미지원 기기에서 실행할 수 없다는 점이다.
</details>

**Q9.** 에뮬레이터 화면에 나온 `ANGLE`, `Vulkan`, `Metal`은 무엇을 뜻하는가? OpenGL ES와 Vulkan은 어떤 관계인가?

<details><summary>짧은 답</summary>

에뮬레이터는 GLES 호출을 호스트 그래픽스 API(Mac에서는 Metal, SwiftShader 모드에서는 Vulkan)로 번역한다. ANGLE은 GLES를 Vulkan 등 다른 API 위에서 구현하는 계층이다.
Vulkan은 GLES의 후속 API이며, 드라이버가 해 주던 상태 관리·동기화를 개발자가 직접 한다.
</details>

**Q10.** `GLSurfaceView`가 대신해 주는 일은 무엇인가? `onPause`에서 `surfaceView.onPause()`를 부르지 않으면 어떻게 되는가?

<details><summary>짧은 답</summary>

EGL 디스플레이·컨텍스트·서피스를 만들고, 별도 렌더 스레드에서 `Renderer` 콜백을 호출한다.
`onPause()`를 부르지 않으면 백그라운드에서도 렌더 스레드와 EGL 서피스가 남아 리소스를 계속 쓴다.
</details>

### 다음 주 주제 후보

- 변환 행렬(Model·View·Projection): `uScale`을 투영 행렬로 일반화하고 도형을 회전·이동한다.
- 텍스처: 이미지를 삼각형에 입히고 UV 좌표와 샘플링을 이해한다.
- 시간 기반 애니메이션: `uTime` 유니폼과 `RENDERMODE_CONTINUOUSLY`.

## 참고 자료

- [Android: OpenGL ES 개요](https://developer.android.com/develop/ui/views/graphics/opengl/about-opengl)
- [Khronos: OpenGL ES 3.2 사양](https://registry.khronos.org/OpenGL/specs/es/3.2/es_spec_3.2.pdf), [GLSL ES 3.20 사양](https://registry.khronos.org/OpenGL/specs/es/3.2/GLSL_ES_Specification_3.20.pdf)
- [LearnOpenGL: Hello Triangle](https://learnopengl.com/Getting-started/Hello-Triangle) (데스크톱 OpenGL 기준이지만 파이프라인 설명은 같다)
