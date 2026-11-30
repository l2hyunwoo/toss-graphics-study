# 4. 셰이더

**이 장에서 답할 질문**
- Vertex Shader와 Fragment Shader는 각각 언제, 몇 번 실행되고 무엇을 하는가?
- attribute, uniform, `out`/`in` 변수는 어떻게 구별해 쓰는가?
- 꼭짓점 색은 세 개뿐인데 삼각형 안의 그라데이션은 누가 만드는가?
- 셰이더는 어떻게 컴파일되어 GPU에 올라가는가?

## 셰이더란

**셰이더**는 GPU에서 실행되는 작은 프로그램이다. C와 비슷한 **GLSL ES**(OpenGL ES Shading Language)로 쓴다.
CPU 프로그램과 달리, 같은 셰이더가 정점 수천 개·픽셀 수십만 개에 대해 **동시에** 실행된다. 그래서 셰이더 코드는 "정점 하나" 또는 "프래그먼트 하나"만 생각하고 작성한다.

첫 줄의 `#version 320 es`는 GLSL ES 3.20 문법을 쓴다는 선언이다. OpenGL ES 3.2와 짝을 이룬다([8장](08-versions-and-compose.md)).

## Vertex Shader

```glsl
#version 320 es

layout(location = 0) in vec2 aPosition;
layout(location = 1) in vec3 aColor;
uniform vec2 uScale;
out vec3 vColor;

void main() {
    vColor = aColor;
    gl_Position = vec4(aPosition * uScale, 0.0, 1.0);
}
```

- **실행 횟수:** 정점마다 한 번. 삼각형은 3번, 원은 66번, 합계 69번 실행된다.
- **필수 출력:** `gl_Position`(클립 공간 좌표, `vec4`) 하나다. 이 값이 없으면 GPU는 정점의 위치를 알 수 없다.
- **하는 일:** 정점의 위치를 화면 좌표계로 옮기고, Fragment Shader에 넘길 값(`vColor`)을 출력한다.
- `vec4(x, y, 0.0, 1.0)`에서 z는 깊이(이번 주는 0), w는 원근 나눗셈용 값이다. w가 1이면 클립 좌표가 그대로 NDC가 된다.

## Fragment Shader

```glsl
#version 320 es

precision mediump float;
in vec3 vColor;
out vec4 fragColor;

void main() {
    fragColor = vec4(vColor, 1.0);
}
```

- **실행 횟수:** 프래그먼트마다 한 번. 두 도형이 덮는 픽셀 수만큼이므로 1080×2340 화면에서 수십만 번 실행된다.
- **하는 일:** 프래그먼트 하나의 최종 색(RGBA, 각 0~1)을 정한다.
- **`precision mediump float;`:** GLSL ES의 Fragment Shader에는 `float`의 기본 정밀도가 없다. 이 선언을 빼면 컴파일 오류가 난다. 모바일 GPU는 낮은 정밀도로 연산할 때 더 빠르고 전력을 덜 쓸 수 있어서 정밀도를 직접 고르게 했다. 색 계산은 `mediump`로 충분하고, 큰 좌표나 시간 값처럼 범위가 넓은 값은 `highp`가 필요하다.

실행 횟수 차이 때문에 셰이더 비용을 줄일 때는 보통 Fragment Shader를 먼저 본다. 모바일은 해상도가 높고 메모리 대역폭이 작아서 프래그먼트 쪽 비용(fill rate)이 병목이 되기 쉽다.

## 세 종류의 입력

| 종류 | 선언 | 값이 바뀌는 단위 | 값을 넣는 곳 | 이 앱의 예 |
|---|---|---|---|---|
| attribute | Vertex Shader의 `in` | 정점마다 | VBO + VAO(`glVertexAttribPointer`) | `aPosition`, `aColor` |
| uniform | `uniform` | 그리기 호출마다(호출 동안 고정) | CPU에서 `glUniform*` | `uScale` |
| varying | Vertex의 `out` → Fragment의 `in` | 프래그먼트마다(보간됨) | Vertex Shader가 출력 | `vColor` |

이름 앞의 `a`, `u`, `v`는 각각 attribute, uniform, varying을 뜻하는 관례다. 문법 규칙은 아니다.

`location` 번호는 VAO 설정과 맞아야 한다. `layout(location = 0) in vec2 aPosition`은 `glVertexAttribPointer(0, ...)`로 설정한 데이터를 받는다.

**`uScale`을 attribute로 넣으면?** 동작은 같지만, 모든 정점에 같은 값을 중복 저장하게 된다. 화면이 회전할 때마다 버퍼 전체를 다시 올려야 한다. 모든 정점에 같은 값은 uniform이 맞다.

## 보간: 그라데이션은 누가 만드나

삼각형 꼭짓점은 빨강·초록·파랑뿐인데 내부는 부드러운 그라데이션이다.
이 그라데이션은 Fragment Shader가 아니라 **래스터라이저**가 만든다.

1. Vertex Shader가 세 정점에 대해 `vColor`를 각각 출력한다.
2. 래스터라이저가 프래그먼트마다 "세 꼭짓점에서 얼마나 가까운지"(무게중심 좌표)를 계산한다.
3. 그 비율로 세 `vColor`를 섞은 값을 Fragment Shader의 `in vec3 vColor`로 넘긴다.

Fragment Shader는 섞인 값을 그대로 출력할 뿐이다. 원도 같은 원리로 중심의 흰색과 테두리 색이 섞인다.

**`flat`을 붙이면:** `flat out vec3 vColor;`와 `flat in vec3 vColor;`로 바꾸면 보간하지 않는다. 삼각형 하나의 모든 프래그먼트가 한 정점(provoking vertex, OpenGL ES에서는 삼각형의 마지막 정점)의 값을 그대로 쓴다. 직접 바꿔 보면 차이가 바로 보인다.

## 컴파일과 링크

셰이더 소스는 실행 중에 GPU 드라이버가 컴파일한다. 기기마다 GPU 기계어가 다르기 때문이다.

```kotlin
// Shaders.kt
val shader = glCreateShader(GL_VERTEX_SHADER)  // 셰이더 객체 생성
glShaderSource(shader, source)                 // 소스 문자열 전달
glCompileShader(shader)                        // 드라이버가 GPU 기계어로 컴파일
glGetShaderiv(shader, GL_COMPILE_STATUS, ...)  // 성공 여부 확인, 실패 시 glGetShaderInfoLog로 이유 확인

val program = glCreateProgram()
glAttachShader(program, vertexShader)
glAttachShader(program, fragmentShader)
glLinkProgram(program)                         // 두 셰이더를 연결(out/in 이름·타입 대조)
```

- **컴파일:** 셰이더 하나의 문법을 검사하고 기계어로 바꾼다.
- **링크:** Vertex Shader와 Fragment Shader를 하나의 **프로그램**으로 묶는다. 이때 `out vColor`와 `in vColor`의 이름·타입이 맞는지 확인한다.
- 링크 후에는 셰이더 객체가 필요 없어 삭제한다. 프로그램이 컴파일 결과를 가지고 있다.
- 그릴 때는 `glUseProgram(program)`으로 사용할 프로그램을 고른다.

컴파일이 실패하면 이 앱은 `Shader compile failed: <드라이버 로그>` 예외를 던진다.

> **직접 확인:** ES 3.1 에뮬레이터에서 `#version 320 es` 셰이더를 컴파일하면 `ERROR: unsupported shader version` 로그와 함께 실패했다.

## 정리

- Vertex Shader는 정점마다 실행되어 위치(`gl_Position`)를 정하고, Fragment Shader는 프래그먼트마다 실행되어 색을 정한다.
- 정점마다 다른 값은 attribute, 그리기 호출 전체에 같은 값은 uniform, 정점에서 프래그먼트로 넘길 값은 `out`/`in`이다.
- 그라데이션은 래스터라이저의 보간이 만든다.
- 셰이더는 실행 중에 드라이버가 컴파일하고, 두 셰이더를 링크해 프로그램으로 쓴다.
