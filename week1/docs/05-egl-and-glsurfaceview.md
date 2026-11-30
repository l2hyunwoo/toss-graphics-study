# 5. EGL과 GLSurfaceView

**이 장에서 답할 질문**
- GL과 EGL은 무엇이 다른가?
- "GL을 실행하기 위한 준비"란 구체적으로 무엇인가?
- GL 컨텍스트와 Surface는 무엇이 다른가?
- `GLSurfaceView`는 무엇을 대신 해 주는가?
- GL 함수는 어느 스레드에서 불러야 하고, 그것을 어떻게 아는가?

## GL과 EGL

구분 기준은 하나다. **"GL 바깥 세상(OS)을 아는가?"**

- **GL**(OpenGL ES)은 GPU 안에서 일어나는 일만 다룬다. 셰이더를 실행하고, 버퍼를 읽고, 픽셀 값을 계산한다. 창, 화면, 스레드, 다른 프로세스는 전혀 모른다.
- **EGL**은 GL과 OS 사이의 경계만 다룬다. 어느 GPU를 쓸지, OS가 준 창(Surface)을 어떻게 그림 대상으로 연결할지, 어느 스레드에 붙일지, 다 그린 결과를 어떻게 OS에 넘길지를 정한다.

요리로 비유하면 GL은 요리 자체(레시피, 재료 손질, 굽기)이고, EGL은 주방 배정과 서빙(어느 주방을 쓸지, 어느 접시에 담을지, 완성된 요리를 홀로 내보내기)이다.

| | OpenGL ES (GL) | EGL |
|---|---|---|
| 다루는 것 | 그리기: 셰이더, 버퍼, 상태, 그리기 명령 | 연결: 디스플레이, 픽셀 형식, 컨텍스트, 서피스, 스레드, 버퍼 교체 |
| 함수 예 | `glDrawArrays`, `glClear` | `eglCreateContext`, `eglSwapBuffers` |
| Android 라이브러리 | `libGLESv2.so` | `libEGL.so` |

둘 다 Khronos가 정한 표준이다. GL은 플랫폼과 무관하게 만들었기 때문에, 플랫폼마다 EGL에 해당하는 접착 계층이 따로 있다. Windows는 WGL, Linux X11은 GLX, Android는 EGL을 쓴다.

**이 앱에서 우리가 쓴 코드는 전부 GL이다. EGL 호출은 전부 `GLSurfaceView` 안에 숨어 있다.**

## GL을 실행하기 위한 준비

GL 함수만으로는 어느 화면에 그릴지 정할 수 없다. 그리기 전에 다음 준비가 필요하고, 대부분 EGL 작업이다.

| 순서 | 호출 | 하는 일 |
|---|---|---|
| 1 | `eglGetDisplay`, `eglInitialize` | GPU 드라이버와 연결한다. |
| 2 | `eglChooseConfig` | 픽셀 형식을 고른다(RGBA 비트 수, 깊이 버퍼 유무 등). |
| 3 | `eglCreateContext` | **GL 컨텍스트**를 만든다. `setEGLContextClientVersion(3)`이 여기서 쓰인다. |
| 4 | `eglCreateWindowSurface` | Android `Surface`를 EGL이 쓸 수 있는 **EGLSurface**로 감싼다. |
| 5 | `eglMakeCurrent` | 지금 스레드에 "이 컨텍스트로 이 서피스에 그린다"고 묶는다. |
| 매 프레임 | `eglSwapBuffers` | 다 그린 버퍼를 화면 쪽으로 내보낸다([6장](06-to-the-screen.md)). |

여기에 "이 작업을 계속 수행할 전용 스레드 만들기"를 더한 것이 `GLSurfaceView`가 대신 해 주는 일이다.

## GL 컨텍스트와 Surface

한 줄로 말하면 **컨텍스트는 "어떻게 그릴지"에 대한 상태이고, Surface는 "어디에 그릴지"에 대한 픽셀 메모리다.**
화가로 비유하면 컨텍스트는 화가의 머릿속 설정과 도구함이고, Surface는 캔버스다.

| | GL 컨텍스트 | Surface (EGLSurface) |
|---|---|---|
| 담는 것 | GL 상태 전체와 GPU 객체 | 실제 픽셀이 쓰이는 버퍼 |
| 이 앱에서 | 셰이더 프로그램, VAO·VBO, `uScale` 값, `glClearColor` 값, `glViewport` 값, 현재 사용 중인 프로그램 | 1080×2340 크기의 색 버퍼 |
| 크기 | 없다. | 있다. 바뀌면 `onSurfaceChanged`가 호출된다. |
| 누가 쓰나 | GPU 드라이버 내부에서만 쓴다. | 앱이 그린 버퍼를 SurfaceFlinger가 받아 화면에 합성한다. |

둘은 따로 존재할 수 있다.

- 컨텍스트 하나로 여러 Surface에 번갈아 그릴 수 있다. `eglMakeCurrent`로 대상만 바꾸면 된다.
- 앱이 백그라운드로 가면 Surface는 사라진다. 이때 컨텍스트는 남을 수도 있고(`setPreserveEGLContextOnPause(true)`) 함께 사라질 수도 있다.
- 컨텍스트가 사라지면 그 안의 셰이더 프로그램과 버퍼도 모두 사라진다.

컨텍스트라는 **그릇은 EGL이 만들고, 그 안의 내용은 GL이 채운다.** 그래서 GL과 EGL 설명 양쪽에 컨텍스트가 나온다.

## GLSurfaceView

`GLSurfaceView`는 위의 준비를 대신 해 주는 `SurfaceView` 하위 클래스다. 개발자는 `Renderer`의 콜백 세 개만 구현한다.

| 콜백 | 호출 시점 | 이 앱에서 하는 일 |
|---|---|---|
| `onSurfaceCreated` | GL 컨텍스트가 만들어진 직후. 컨텍스트가 사라졌다가 다시 만들어질 때도 호출된다. | GL 버전 확인, 셰이더 컴파일·링크, VBO·VAO 생성 |
| `onSurfaceChanged` | Surface 크기가 정해지거나 바뀔 때(화면 회전 등) | `glViewport`, `uScale` 설정 |
| `onDrawFrame` | 프레임을 그릴 때마다. 끝나면 `GLSurfaceView`가 `eglSwapBuffers`를 호출한다. | `glClear`, `glDrawArrays` |

### 렌더 모드

| 모드 | 동작 |
|---|---|
| `RENDERMODE_CONTINUOUSLY` | 쉬지 않고 계속 그린다. 애니메이션에 쓴다. |
| `RENDERMODE_WHEN_DIRTY` | Surface가 만들어지거나 바뀌었을 때, 또는 `requestRender()`를 호출했을 때만 그린다. |

이 앱은 정지 화면이라 `WHEN_DIRTY`를 쓴다.

### 생명주기

Activity의 `onPause`·`onResume`에서 `GLSurfaceView.onPause()`·`onResume()`을 반드시 호출한다.

```kotlin
override fun onResume() { super.onResume(); surfaceView.onResume() }
override fun onPause()  { surfaceView.onPause(); super.onPause() }
```

`onPause()`는 렌더 스레드를 멈추고 보통 EGL 컨텍스트를 해제한다. 부르지 않으면 백그라운드에서도 렌더 스레드와 EGL 리소스가 남는다.
컨텍스트가 해제되면 GPU 리소스도 사라지므로, 셰이더와 버퍼는 `onSurfaceCreated`에서 만든다. 다시 돌아왔을 때 `onSurfaceCreated`가 다시 호출되어 새로 만들어진다.

### 별도 레이어

`GLSurfaceView`는 `SurfaceView`이므로 앱 UI와 **별개의 레이어**에 그려지고, 시스템이 두 레이어를 겹친다.
그래서 GL 화면 위에 일반 `View`(이 앱의 GL 버전 표시 `TextView`)를 겹쳐 둘 수 있다. 실제 레이어 구조는 [6장](06-to-the-screen.md)에서 확인한다.

## GL 호출과 current 컨텍스트

**GL 호출**은 `GLES30.glXxx(...)` 함수를 부르는 것이다. 핵심은 GL 함수에 "어느 컨텍스트에 대해"라는 인자가 없다는 점이다.

```kotlin
GLES30.glUseProgram(program)   // 어느 컨텍스트의 program인지 인자가 없다
```

드라이버는 **이 함수를 부른 스레드에 지금 current인 컨텍스트**를 암묵적으로 대상으로 삼는다. 컨텍스트를 current로 만드는 것이 위 표의 `eglMakeCurrent`다.

| 호출한 스레드 | 결과 |
|---|---|
| 컨텍스트가 current인 GL 스레드 | 정상 동작한다. |
| current 컨텍스트가 없는 스레드(예: 메인 스레드) | 아무 일도 일어나지 않는다. 로그에 `call to OpenGL ES API with no current context` 오류가 남는다. |

또 대부분의 GL 호출은 바로 실행되지 않는다. 드라이버가 명령 버퍼에 쌓았다가 GPU가 나중에 비동기로 처리한다. `glDrawArrays`가 반환됐다고 그림이 다 그려진 것은 아니다([6장](06-to-the-screen.md), [7장](07-under-the-gl-call.md)).

## 스레드 넘나들기: `queueEvent`와 `runOnUiThread`

Android에는 두 가지 스레드 규칙이 있다.

- GL 호출은 컨텍스트가 current인 GL 스레드에서만 동작한다.
- View는 메인(UI) 스레드에서만 바꿀 수 있다. 다른 스레드에서 바꾸면 `CalledFromWrongThreadException`이 발생한다.

두 스레드 사이에 작업을 넘길 때 쓰는 함수가 방향별로 하나씩 있다.

| | `queueEvent { }` | `runOnUiThread { }` |
|---|---|---|
| 소속 | `GLSurfaceView`의 메서드 | `Activity`의 메서드 |
| 실행 스레드 | GL 스레드 | 메인(UI) 스레드 |
| 안에서 할 수 있는 일 | GL 호출 | View 변경 |
| 쓰는 경우 | UI 이벤트로 GL 상태를 바꿀 때 | GL 쪽 결과를 UI에 보여 줄 때 |

이 앱은 `runOnUiThread`를 쓴다. `onSurfaceCreated`는 GL 스레드에서 실행되는데, 거기서 읽은 GL 버전을 `TextView`에 표시해야 하기 때문이다.

```kotlin
// MainActivity: ShapeRenderer가 GL 스레드에서 onInfo를 부르면 메인 스레드로 넘긴다
ShapeRenderer(assets) { info -> runOnUiThread { label.text = info } }
```

`queueEvent`는 반대 방향이다. 예를 들어 화면을 탭하면 배경색을 바꾸려면 다음과 같이 쓴다.

```kotlin
surfaceView.setOnClickListener {          // 메인 스레드
    surfaceView.queueEvent {              // GL 스레드로 넘긴다
        GLES30.glClearColor(0.3f, 0f, 0f, 1f)
    }
    surfaceView.requestRender()           // WHEN_DIRTY 모드라 다시 그려 달라고 요청한다
}
```

클릭 리스너 안에서 `glClearColor`를 바로 부르면 메인 스레드에는 current 컨텍스트가 없어서 아무 효과가 없다.

## 지금 어느 스레드인지 어떻게 아나

코드 문법에는 스레드 표시가 없다. **함수는 자신을 부른 쪽의 스레드에서 실행된다.** 그래서 호출 경로를 거슬러 올라가 "누가 이 콜백을 부르는가"를 확인한다.

1. **문서 계약:** `GLSurfaceView.Renderer`의 콜백은 `GLSurfaceView`가 만든 렌더 스레드에서 호출된다고 문서에 적혀 있다. 콜백은 부르는 쪽이 스레드를 정한다.
2. **어노테이션:** androidx는 `@MainThread`, `@UiThread`, `@WorkerThread`로 표시하고, Lint가 잘못된 스레드 호출을 경고한다. 예를 들어 androidx `GLRenderer.RenderCallback.onDrawFrame`에는 `@WorkerThread`가 붙어 있다. 오래된 `GLSurfaceView`에는 이런 어노테이션이 없다.
3. **실행 중에 확인:**
   ```kotlin
   Log.d("thread", Thread.currentThread().name)          // 예: "GLThread 42"
   Looper.myLooper() == Looper.getMainLooper()           // 메인 스레드인가
   EGL14.eglGetCurrentContext() != EGL14.EGL_NO_CONTEXT  // current GL 컨텍스트가 있는가
   ```
4. **디버거:** 중단점에서 멈추면 스레드 이름과 호출 스택이 보인다.

> **직접 확인:** 에뮬레이터에서 셰이더 컴파일이 실패했을 때 크래시 로그가 `FATAL EXCEPTION: GLThread 42`였다. 셰이더 컴파일(`onSurfaceCreated`)이 `GLSurfaceView`의 GL 스레드에서 실행됐다는 뜻이다.

Kotlin 코루틴은 이 문제를 코드에 드러낸다. `withContext(Dispatchers.Main) { }`처럼 실행할 스레드를 명시한다. 콜백 방식인 `GLSurfaceView`에는 이런 표시가 없다.

## 정리

- GL은 GPU 안의 그리기만, EGL은 GL과 OS의 연결만 다룬다. 이 앱의 EGL은 전부 `GLSurfaceView`가 처리한다.
- 컨텍스트는 "어떻게 그릴지"의 상태, Surface는 "어디에 그릴지"의 픽셀 버퍼다.
- GL 함수는 컨텍스트가 current인 스레드에서만 동작한다. UI와 주고받을 때는 `queueEvent`(→ GL 스레드)와 `runOnUiThread`(→ 메인 스레드)를 쓴다.
