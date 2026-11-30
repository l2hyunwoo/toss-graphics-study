# 8. 버전과 Compose

**이 장에서 답할 질문**
- Android에서 쓸 수 있는 OpenGL 최신 버전은 무엇인가? 왜 에뮬레이터에서는 안 그려지는가?
- 이 앱은 ES 3.2 기능을 쓰는가? 3.2로 고정해서 얻고 잃는 것은?
- Compose에서는 GL을 어떻게 쓰는가?

## OpenGL ES 버전

Android에서 쓸 수 있는 OpenGL 최신 버전은 **OpenGL ES 3.2**(Android 7.0, API 24부터)다.
데스크톱용 OpenGL 4.x는 Android에서 쓸 수 없다. OpenGL ES 3.2 이후의 그래픽스 API는 OpenGL이 아니라 **Vulkan**이다. Vulkan은 드라이버가 해 주던 상태 관리와 동기화를 개발자가 직접 하는 저수준 API다.

ES 3.2를 지원하는지는 기기의 GPU 드라이버가 정한다. 이 앱의 설정은 다음과 같다.

- 셰이더 첫 줄을 `#version 320 es`로 고정했다.
- `AndroidManifest.xml`에 `<uses-feature android:glEsVersion="0x00030002" android:required="true" />`를 선언했다. Google Play는 ES 3.2가 없는 기기에 이 앱을 노출하지 않는다.
- `setEGLContextClientVersion(3)`은 ES 3.x 컨텍스트를 요청한다. 드라이버는 지원하는 가장 높은 3.x 버전을 준다.
- `onSurfaceCreated`에서 실제 버전을 확인한다. 3.0·3.1이면 그리지 않고 화면에 `OpenGL ES 3.2 is not supported on this device.`를 표시한다. 이 확인이 없으면 셰이더 컴파일 실패로 앱이 종료된다.

> **직접 확인**
>
> | 환경 | 보고된 GL 버전 | 결과 |
> |---|---|---|
> | 실기기, Adreno 840 | OpenGL ES 3.2 | 정상 표시 |
> | 에뮬레이터(API 36, Apple Silicon Mac), `-gpu host` | OpenGL ES 3.0 (Metal 위에서 번역) | 미지원 문구 표시 |
> | 에뮬레이터, `-gpu swiftshader_indirect` | OpenGL ES 3.1 (ANGLE, SwiftShader Vulkan) | 미지원 문구 표시 |

에뮬레이터는 GL 호출을 호스트의 그래픽스 API로 번역해서 실행한다. Mac 호스트 모드에서는 Metal로, SwiftShader 모드에서는 CPU로 구현한 Vulkan(SwiftShader) 위에서 실행한다.
**ANGLE**은 GL ES 호출을 Vulkan 같은 다른 그래픽스 API로 번역하는 구현 계층이다. 에뮬레이터 화면의 GPU 이름에 나오는 `ANGLE`, `Vulkan`, `Metal`이 이 번역 경로를 나타낸다.

### 3.2로 고정해서 얻는 것과 잃는 것

이 앱의 셰이더는 ES 3.2에서 새로 생긴 기능을 쓰지 않는다. `#version 300 es`로 바꿔도 똑같이 동작한다.
ES 3.2가 추가한 대표 기능은 Geometry Shader, Tessellation Shader, ASTC 텍스처 압축 등이다.

| 얻는 것 | 잃는 것 |
|---|---|
| 이후 주차에서 3.2 기능을 바로 쓸 수 있다. | 에뮬레이터와 3.2 미지원 기기에서 실행할 수 없다. |

## Compose에서 GL 쓰기

Compose에는 `GLSurfaceView`처럼 EGL 준비까지 해 주는 GL 전용 컴포저블이 없다. 대신 그릴 `Surface`를 주는 컴포저블이 compose-foundation에 있다.

| 방법 | 기반 | Surface | EGL·GL 스레드 |
|---|---|---|---|
| `AndroidView { GLSurfaceView(it) }` | `GLSurfaceView` | `GLSurfaceView`가 관리 | `GLSurfaceView`가 관리. 지금 코드를 그대로 쓸 수 있다. |
| `AndroidExternalSurface` | `SurfaceView` | `onSurface { surface, width, height -> }`로 받는다. | 직접 관리 |
| `AndroidEmbeddedExternalSurface` | `TextureView` | 위와 같다. | 직접 관리 |

`AndroidExternalSurface`의 사용 형태는 다음과 같다.

```kotlin
AndroidExternalSurface(modifier = Modifier.fillMaxSize()) {
    onSurface { surface, width, height ->
        // 여기서 EGL 컨텍스트·서피스를 만들고 렌더 스레드를 시작한다
        surface.onChanged { newWidth, newHeight -> /* glViewport 갱신 */ }
        surface.onDestroyed { /* 렌더링을 멈추고 EGL 리소스를 해제한다 */ }
    }
}
```

`onSurface`, `onChanged`, `onDestroyed`는 메인 스레드에서 호출된다. GL은 별도 스레드에서 실행해야 하므로, EGL 준비와 렌더 스레드는 직접 만든다. androidx `graphics-core` 라이브러리의 `GLRenderer`가 이 일을 맡아 줄 수 있다. 다만 2026-12-01 기준 최신 버전은 `1.1.0-beta01`로, 아직 stable이 아니다.

**둘 중 무엇을 쓰나:**

- `AndroidExternalSurface`는 별도 레이어다. HWC가 GPU 없이 직접 합성할 수 있어 성능과 전력 면에서 유리하다([6장](06-to-the-screen.md)에서 확인한 구조). androidx 문서도 가능하면 이쪽을 권장한다.
- `AndroidEmbeddedExternalSurface`는 앱 UI 안에 들어간다. 다른 컴포저블 사이에 끼우거나 `graphicsLayer` 효과(회전, 투명도 등)를 적용할 수 있다. 대신 앱 창을 그릴 때 GPU가 한 번 더 그린다.

스터디용으로는 `AndroidExternalSurface`에 EGL과 렌더 스레드를 직접 붙여 보는 것을 권한다. `GLSurfaceView`가 숨겨 둔 [5장](05-egl-and-glsurfaceview.md)의 준비 단계가 코드로 드러난다.

## 정리

- Android의 OpenGL 최신 버전은 ES 3.2이고, 그 다음 세대는 Vulkan이다.
- 이 앱은 3.2를 요구하므로 실기기에서 실행한다. 에뮬레이터는 3.0·3.1만 제공했다.
- Compose에서는 `AndroidExternalSurface`로 Surface를 받고 EGL을 직접 준비하거나, `AndroidView`로 `GLSurfaceView`를 그대로 넣는다.
