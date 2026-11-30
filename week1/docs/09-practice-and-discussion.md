# 9. 실습과 토론

## 실습 과제

직접 바꿔 보고 결과를 스터디에서 공유한다. 괄호 안은 관련 장이다.

1. **색 반전** (4장): `basic.frag`에서 `fragColor = vec4(1.0 - vColor, 1.0);`로 바꾼다. 모든 픽셀이 반전되는 것으로 Fragment Shader가 프래그먼트마다 실행된다는 것을 확인한다.
2. **보간 끄기** (4장): `vColor`의 `out`·`in` 앞에 `flat`을 붙인다. 삼각형 전체가 한 색이 되는 것을 확인하고, 어느 정점의 색인지 확인한다.
3. **컴파일 오류 보기** (4장): `basic.frag`에서 `precision` 줄을 지우고 실행한다. Logcat에서 `Shader compile failed` 메시지를 찾는다.
4. **비율 보정 빼기** (3장): `basic.vert`에서 `* uScale`을 지운다. 원이 세로로 긴 타원이 되는 것을 확인한다.
5. **원의 정체** (3장): `Shapes.kt`의 `CIRCLE_SEGMENTS`를 6, 12, 64로 바꿔 비교한다.
6. **프래그먼트로 원 그리기** (2·4장): 사각형 하나를 그리고, Fragment Shader에서 중심과의 거리가 반지름보다 크면 `discard`한다. 5번 결과와 정점 수·가장자리 품질을 비교한다.
7. **탭해서 색 바꾸기** (5장): `setOnClickListener` 안에서 `queueEvent`로 `glClearColor`를 바꾸고 `requestRender()`를 호출한다. `queueEvent` 없이 바로 부르면 어떻게 되는지도 확인한다.
8. **애니메이션** (4·5장): `uniform float uTime`을 추가하고 `RENDERMODE_CONTINUOUSLY`로 바꿔 삼각형을 회전시킨다.
9. **레이어 관찰** (6장): 앱을 띄운 상태로 `adb shell dumpsys SurfaceFlinger`를 실행해 `SurfaceView` 레이어와 합성 방식을 찾는다. 8번(애니메이션) 적용 전후로 `SurfaceView` 레이어의 `frame` 값이 어떻게 달라지는지 비교한다.

## 토론 (60분)

각자 실행한 결과를 바탕으로 이야기한다. 답은 먼저 말해 본 뒤에 펼친다.

| 시간 | 주제 | 질문 |
|---|---|---|
| 0–10분 | 결과 공유: 각자 기기의 GL 버전·GPU 이름, 실습에서 바꿔 본 것 | |
| 10–20분 | 그래픽스 파이프라인 | Q1–Q3 |
| 20–35분 | 정점 데이터와 셰이더 | Q4–Q7 |
| 35–50분 | 실행 환경과 화면 출력 | Q8–Q10 |
| 50–55분 | 아래층과 버전 | Q11–Q12 |
| 55–60분 | 다음 주 주제 정하기 | |

### 그래픽스 파이프라인

**Q1.** `glDrawArrays` 한 번이 호출된 뒤 GPU에서 일어나는 일을 순서대로 설명해 보자. 각 단계의 입력과 출력은 무엇인가?

<details><summary>짧은 답</summary>

정점 데이터 → Vertex Shader(클립 좌표) → 삼각형 조립·클리핑 → `xyz / w`로 NDC → Viewport 변환(픽셀 좌표) → 래스터화(프래그먼트 + 보간 값) → Fragment Shader(색) → 테스트·블렌딩 → 프레임버퍼. ([2장](02-pipeline.md))
</details>

**Q2.** 이 화면에서 Vertex Shader와 Fragment Shader는 각각 몇 번 실행되는가? 셰이더 비용을 줄일 때 어느 쪽을 먼저 보아야 하는가?

<details><summary>짧은 답</summary>

Vertex Shader는 3 + 66 = 69번이다. Fragment Shader는 두 도형이 덮는 픽셀 수만큼, 수십만 번이다.
모바일은 해상도가 높고 메모리 대역폭이 작아서 프래그먼트 쪽 비용(fill rate)이 병목이 되기 쉽다. ([4장](04-shaders.md))
</details>

**Q3.** 래스터화와 블렌딩은 왜 셰이더로 프로그래밍하지 않고 고정 단계로 두는가? 깊이 버퍼는 어느 단계에서 쓰이는가?

<details><summary>짧은 답</summary>

모든 렌더링에 똑같이 필요하고, 전용 하드웨어로 처리하면 훨씬 빠르기 때문이다. 개발자는 설정값만 바꾼다.
깊이 버퍼는 Per-Fragment 연산의 깊이 테스트에서 쓰이고, early-Z 최적화에서는 Fragment Shader 전에 쓰인다. ([2장](02-pipeline.md))
</details>

### 정점 데이터와 셰이더

**Q4.** 삼각형 꼭짓점은 빨강·초록·파랑뿐인데 내부의 그라데이션은 누가 만드는가? `flat`을 붙이면 어떻게 되는가?

<details><summary>짧은 답</summary>

래스터라이저가 세 정점의 `out` 값을 무게중심 좌표로 보간한다. Fragment Shader는 보간된 값을 받을 뿐이다.
`flat`을 붙이면 보간하지 않고 provoking vertex(OpenGL ES에서는 삼각형의 마지막 정점)의 값을 그대로 쓴다. ([4장](04-shaders.md))
</details>

**Q5.** VBO와 VAO는 왜 둘로 나뉘어 있는가? attribute·uniform·`out`/`in`은 각각 언제 쓰는가? `uScale`을 attribute로 넣으면 무엇이 달라지는가?

<details><summary>짧은 답</summary>

VBO는 데이터, VAO는 읽는 방법이다. 분리해 두면 같은 데이터를 다른 방식으로 읽거나 여러 버퍼를 조합할 수 있다.
정점마다 다른 값은 attribute, 그리기 호출 전체에 같은 값은 uniform, 정점에서 프래그먼트로 넘기며 보간할 값은 `out`/`in`이다.
`uScale`을 attribute로 넣으면 모든 정점에 같은 값을 중복 저장하고, 화면 회전 때마다 버퍼를 다시 올려야 한다. ([3장](03-vertex-data.md), [4장](04-shaders.md))
</details>

**Q6.** 원을 그리는 두 방법을 비교해 보자. (A) 이 앱처럼 `GL_TRIANGLE_FAN`으로 다각형 근사, (B) 사각형을 그리고 Fragment Shader에서 원 밖을 `discard`.

<details><summary>짧은 답</summary>

A는 정점이 많고 가장자리가 각질 수 있지만 Fragment Shader가 단순하다.
B는 정점 4개로 충분하고, 거리 값으로 가장자리를 부드럽게(안티에일리어싱) 만들 수 있다. 대신 사각형 전체에서 Fragment Shader가 실행되고, `discard`는 GPU에 따라 early-Z 최적화를 막을 수 있다.
</details>

**Q7.** `precision mediump float;`는 왜 필요한가? `highp`는 언제 필요한가?

<details><summary>짧은 답</summary>

GLSL ES의 Fragment Shader에는 `float` 기본 정밀도가 없어서 선언이 필요하다. 모바일 GPU는 낮은 정밀도로 연산하면 더 빠르고 전력을 덜 쓸 수 있다.
색 계산은 `mediump`로 충분하다. 큰 좌표나 시간 값처럼 범위가 넓은 값은 `highp`가 필요하다. ([4장](04-shaders.md))
</details>

### 실행 환경과 화면 출력

**Q8.** GL과 EGL의 차이를 한 문장으로 말해 보자. 이 앱에서 EGL 호출은 어디에 있는가?

<details><summary>짧은 답</summary>

GL은 GPU 안의 그리기만 다루고, EGL은 GL과 OS(창, 화면, 스레드)의 연결만 다룬다.
이 앱이 직접 쓴 코드는 전부 GL이고, EGL 호출은 전부 `GLSurfaceView` 안에 있다. ([5장](05-egl-and-glsurfaceview.md))
</details>

**Q9.** GL 컨텍스트와 Surface의 차이는 무엇인가? 클릭 리스너 안에서 `glClearColor`를 바로 부르면 왜 효과가 없는가?

<details><summary>짧은 답</summary>

컨텍스트는 "어떻게 그릴지"의 상태(프로그램, 버퍼, uniform 값 등)이고, Surface는 "어디에 그릴지"의 픽셀 버퍼다.
GL 함수는 호출한 스레드의 current 컨텍스트를 대상으로 한다. 클릭 리스너는 메인 스레드에서 실행되고, 메인 스레드에는 current 컨텍스트가 없다. `queueEvent`로 GL 스레드에 넘겨야 한다. ([5장](05-egl-and-glsurfaceview.md))
</details>

**Q10.** `onDrawFrame`이 끝난 뒤 픽셀이 화면에 보이기까지 무슨 일이 일어나는가? 버퍼가 3개인데 프레임 순서가 섞이지 않는 이유는?

<details><summary>짧은 답</summary>

`eglSwapBuffers`가 명령을 제출하고 버퍼를 fence와 함께 BufferQueue에 넣는다. GPU가 나중에 버퍼를 채우고, SurfaceFlinger가 VSYNC 때 fence를 확인한 뒤 다른 레이어와 합성한다. 이 앱은 HWC가 GPU 없이 직접 합성했다(`DEVICE`).
큐 하나에 버퍼 3개가 FIFO로 돌고, 버퍼 하나에는 프레임 하나가 통째로 들어간다. GPU도 제출 순서대로 실행한다. ([6장](06-to-the-screen.md))
</details>

### 아래층과 버전

**Q11.** 제조사마다 GPU 드라이버가 다른데 APK 하나가 모든 기기에서 동작하는 이유는? GL 호출의 JNI 비용은 걱정해야 하는가?

<details><summary>짧은 답</summary>

드라이버는 앱이 아니라 기기의 `/vendor`에 있고, Android EGL 로더가 `ro.hardware.egl` 값으로 찾아 불러온다. 이 앱 APK에는 `.so`가 0개다.
JNI 한 번은 수십 나노초 수준이고 프레임당 호출이 몇 번뿐이라 문제가 되지 않는다. 큰 데이터는 `glBufferData`로 한 번 올리고, 드라이버도 명령을 묶어 제출한다. 줄여야 할 것은 draw call 수다. ([7장](07-under-the-gl-call.md))
</details>

**Q12.** 이 앱은 ES 3.2에서 새로 생긴 기능을 쓰는가? 그렇다면 `320 es`로 고정해서 얻는 것과 잃는 것은 무엇인가?

<details><summary>짧은 답</summary>

쓰지 않는다. ES 3.2는 Geometry Shader, Tessellation Shader, ASTC 텍스처 등을 추가했지만 이 셰이더는 `300 es`에서도 똑같이 동작한다.
얻는 것은 이후 주차에서 3.2 기능을 바로 쓸 수 있다는 점이고, 잃는 것은 에뮬레이터와 3.2 미지원 기기에서 실행할 수 없다는 점이다. ([8장](08-versions-and-compose.md))
</details>

### 다음 주 주제 후보

- **변환 행렬**(Model·View·Projection): `uScale`을 투영 행렬로 일반화하고 도형을 회전·이동한다.
- **텍스처**: 이미지를 삼각형에 입히고 UV 좌표와 샘플링을 이해한다.
- **Compose로 옮기기**: `AndroidExternalSurface`에 EGL과 렌더 스레드를 직접 붙인다.

## 참고 자료

- [Android: OpenGL ES 개요](https://developer.android.com/develop/ui/views/graphics/opengl/about-opengl)
- [Android: 그래픽 아키텍처(BufferQueue, SurfaceFlinger, HWC)](https://source.android.com/docs/core/graphics/architecture)
- [Khronos: OpenGL ES 3.2 사양](https://registry.khronos.org/OpenGL/specs/es/3.2/es_spec_3.2.pdf), [GLSL ES 3.20 사양](https://registry.khronos.org/OpenGL/specs/es/3.2/GLSL_ES_Specification_3.20.pdf)
- [Khronos: EGL 사양](https://registry.khronos.org/EGL/)
- [LearnOpenGL: Hello Triangle](https://learnopengl.com/Getting-started/Hello-Triangle) (데스크톱 OpenGL 기준이지만 파이프라인 설명은 같다)
