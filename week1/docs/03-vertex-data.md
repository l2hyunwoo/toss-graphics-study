# 3. 정점 데이터

**이 장에서 답할 질문**
- GPU에 무엇을 어떤 형식으로 넘기는가?
- VBO와 VAO는 무엇이고 왜 둘로 나뉘는가?
- 화면 좌표는 어떻게 정해지고, 원이 타원이 되지 않게 하려면 어떻게 하는가?
- 원은 어떻게 그리는가?

## 정점이란

**정점(vertex)** 은 도형의 꼭짓점 하나에 대한 데이터 묶음이다. 위치뿐 아니라 색, 텍스처 좌표 같은 값(속성, attribute)을 함께 가질 수 있다.
이 앱의 정점은 위치 2개(x, y)와 색 3개(r, g, b), 모두 `float` 5개로 이루어진다.

```kotlin
// Shapes.kt — 삼각형 정점 3개
0.0f, 0.95f,     1f, 0f, 0f,   // 위: 빨강
-0.5f, 0.15f,    0f, 1f, 0f,   // 왼쪽 아래: 초록
0.5f, 0.15f,     0f, 0f, 1f,   // 오른쪽 아래: 파랑
```

이처럼 한 정점의 속성을 붙여서 나열하는 방식을 **interleaved(교차 배치)** 라고 한다.

## VBO: 정점 데이터를 GPU 메모리로

**VBO**(Vertex Buffer Object)는 정점 데이터를 담은 GPU 메모리 블록이다.

이 앱은 삼각형 정점 3개와 원 정점 66개를 VBO **하나**에 넣는다.
크기는 69개 × `float` 5개 × 4바이트 = **1,380바이트**다. 앱을 시작할 때 `glBufferData`로 한 번 올리고, 프레임마다 다시 보내지 않는다.

```kotlin
GLES30.glGenBuffers(1, ids, 1)                       // 버퍼 이름(번호) 하나를 만든다
GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[1])  // 지금부터 이 버퍼를 다룬다
GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, size, buffer, GLES30.GL_STATIC_DRAW)  // 데이터를 복사한다
```

`ByteBuffer.allocateDirect`로 만든 버퍼를 넘기는 이유는 [7장](07-under-the-gl-call.md)에서 설명한다.

## VAO: 버퍼를 읽는 방법을 기록

VBO는 그냥 바이트 덩어리다. GPU는 1,380바이트 중 어디가 위치이고 어디가 색인지 모른다.
**VAO**(Vertex Array Object)는 "이 버퍼를 어떻게 읽을지"를 기록한 객체다. 데이터 자체는 담지 않는다.

```kotlin
// location 0 = aPosition: float 2개, 정점 시작에서 0바이트 위치
GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, STRIDE, 0)
// location 1 = aColor: float 3개, 정점 시작에서 8바이트 위치
GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, STRIDE, 2 * Float.SIZE_BYTES)
```

```
한 정점 = 20바이트 (stride)
| x | y | r | g | b | x | y | r | g | b | ...
|<-pos->|<-- color -->|
 offset 0   offset 8
```

VAO가 있으면 그릴 때 `glBindVertexArray(vao)` 한 줄로 이 설정 전체가 복원된다. VAO가 없으면 매 프레임 `glVertexAttribPointer`를 다시 불러야 한다.

**왜 둘로 나뉘나:** 같은 데이터를 다른 방식으로 읽거나, 여러 버퍼를 조합해서 읽을 수 있게 하기 위해서다. 데이터(VBO)와 읽는 방법(VAO)을 분리한 설계다.

## 좌표: NDC와 화면 비율 보정

Vertex Shader가 출력한 위치는 최종적으로 **NDC**(Normalized Device Coordinates, 정규화 장치 좌표)가 된다.
NDC는 화면 크기와 무관하게 x, y 모두 −1(왼쪽·아래)에서 1(오른쪽·위)까지다.

문제는 화면이 정사각형이 아니라는 점이다. 1080×2340 세로 화면에서는 다음과 같다.

| 축 | NDC 1단위의 픽셀 수 |
|---|---|
| x | 1080 / 2 = 540픽셀 |
| y | 2340 / 2 = 1170픽셀 |

보정 없이 반지름 0.45인 원을 그리면 세로가 두 배 넘게 긴 타원이 된다.

이 앱은 `uScale`이라는 uniform 값으로 긴 축을 화면 비율만큼 줄인다.

```kotlin
// ShapeRenderer.onSurfaceChanged
val aspect = width.toFloat() / height           // 1080 / 2340 ≈ 0.46
if (aspect > 1f) glUniform2f(scaleLocation, 1f / aspect, 1f)   // 가로 화면: x를 줄인다
else             glUniform2f(scaleLocation, 1f, aspect)        // 세로 화면: y를 줄인다 → (1, 0.46)
```

Vertex Shader가 위치에 `uScale`을 곱하면 x, y의 1단위가 같은 픽셀 수가 되어 원이 둥글게 보인다.
다음 주차에서 다룰 **투영 행렬**(projection matrix)이 이 역할을 일반화한 것이다.

## 그 밖의 상태 설정 함수

| 함수 | 하는 일 |
|---|---|
| `glViewport(0, 0, width, height)` | NDC를 Surface의 어느 픽셀 영역으로 옮길지 정한다. |
| `glClearColor(0.08f, 0.08f, 0.1f, 1f)` | `glClear`가 화면을 지울 때 쓸 색을 **설정만** 한다. 실제로 지우는 것은 `glClear`다. |
| `glClear(GL_COLOR_BUFFER_BIT)` | 색 버퍼 전체를 설정된 색으로 채운다. |

이 값들은 호출할 때마다 GPU로 가는 것이 아니라 **GL 컨텍스트**에 상태로 저장된다([5장](05-egl-and-glsurfaceview.md)).

## 원 그리기

GPU는 점·선·삼각형만 그린다. 원은 삼각형 여러 개로 근사한다.

- **`GL_TRIANGLE_FAN`:** 첫 정점(중심)과 연속한 두 정점으로 삼각형을 만든다. 정점 N+2개로 삼각형 N개를 그린다.
- 이 앱은 테두리를 64조각으로 나눈다. 마지막에 첫 테두리 정점을 한 번 더 넣어야 원이 닫힌다. 그래서 정점 수는 1(중심) + 64 + 1 = 66개다.
- 중심은 흰색, 테두리는 색상환 색으로 두었다. 보간 결과 중심에서 바깥으로 색이 번지는 원이 된다.

`CIRCLE_SEGMENTS`를 6으로 줄이면 육각형이 된다. 화면의 원이 실제로는 다각형이라는 것을 확인할 수 있다.

## 정리

- 정점은 위치·색 같은 속성의 묶음이다. VBO는 그 데이터를, VAO는 읽는 방법을 담는다.
- GPU 좌표는 NDC(−1~1)다. 화면 비율을 보정하지 않으면 원이 타원이 된다.
- 원은 삼각형 여러 개(`GL_TRIANGLE_FAN`)로 만든 다각형이다.
