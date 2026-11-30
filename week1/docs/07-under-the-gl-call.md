# 7. GL 호출의 아래층

**이 장에서 답할 질문**
- `GLES30.glDrawArrays`를 부르면 실제로 어디로 가는가?
- GPU 드라이버는 무엇과 무엇을 연결하는가?
- 제조사마다 다른 드라이버가 앱에 모두 들어가서 용량이 커지지 않는가?
- JNI 왕복 비용이 있다면, 작은 호출 여러 번보다 큰 데이터 한 번이 낫지 않은가?

## 호출 경로

```
앱 (Kotlin: GLES30.glDrawArrays)
  │ JNI
  ▼
libGLESv2.so            Android가 제공하는 진입점. 호출을 제조사 드라이버로 넘긴다.
  ▼
libGLESv2_adreno.so     사용자 공간 드라이버(UMD). 대부분의 일을 여기서 한다.
  │                     - GL 상태 검사, GLSL을 GPU 기계어로 컴파일
  │                     - 명령 버퍼(command buffer)에 GPU 명령을 기록
  │ ioctl (시스템 콜)
  ▼
/dev/kgsl-3d0           커널 드라이버(KMD, Qualcomm KGSL)
  │                     - GPU 메모리 할당, 명령 버퍼 제출, 완료 신호(fence) 관리
  ▼
GPU 하드웨어 (Adreno 840)
```

- **JNI**(Java Native Interface)는 Kotlin·Java 코드에서 C/C++ 네이티브 함수를 부르는 다리다. `GLES30` 클래스의 메서드는 JNI로 네이티브 GL 함수를 부른다.
- **드라이버의 역할**은 GL API 호출을 GPU 하드웨어가 이해하는 명령 바이트로 바꾸는 것이다. 사용자 공간(UMD)과 커널 공간(KMD) 두 부분으로 나뉜다.
- **ioctl**은 사용자 공간 프로그램이 커널 드라이버에 요청을 보내는 시스템 콜이다.

Mali GPU를 쓰는 기기라면 같은 자리에 Mali 드라이버 파일과 `/dev/mali0`이 있다.

## 드라이버는 앱에 들어 있지 않다

제조사마다 드라이버가 다르지만, 드라이버는 앱이 아니라 **기기에 미리 설치되어 있다.** 그래서 앱 용량은 늘지 않는다.

> **직접 확인** (실기기 Adreno 840)
>
> | 확인 | 결과 |
> |---|---|
> | 이 앱 APK 안의 `.so` 파일 수 | 0개. APK 크기는 약 860KB이고 대부분 Kotlin 표준 라이브러리다. |
> | `/system/lib64/libGLESv2.so` | 117KB. Android OS에 포함된 공통 진입점이다. |
> | `/vendor/lib64/egl/libGLESv2_adreno.so` | 4.7MB. 기기 제조사가 펌웨어에 넣은 실제 드라이버다. |
> | `/dev/kgsl-3d0` | 있음. Adreno 커널 드라이버 장치 파일이다. |
> | `adb shell getprop ro.hardware.egl` | `adreno` |

동작 순서는 다음과 같다.

1. 앱은 Android가 제공하는 `GLES30` 클래스를 부를 뿐이고, 드라이버를 포함하지 않는다.
2. 앱이 GL을 처음 쓸 때 Android의 EGL 로더가 `ro.hardware.egl` 값을 읽는다.
3. 로더는 `/vendor/lib64/egl/libGLESv2_<값>.so`, 이 기기에서는 `libGLESv2_adreno.so`를 불러온다.

기기마다 자기 GPU에 맞는 드라이버 **하나만** 들어 있다. 그래서 같은 APK가 어느 GPU에서나 동작한다.
`/system`은 Google이 만든 Android 공통 부분이고, `/vendor`는 칩·기기 제조사가 넣는 하드웨어 전용 부분이다. GPU 드라이버는 `/vendor`에 속한다.

## 호출 비용: 이미 "한 번에" 보내는 구조다

JNI 호출에는 왕복 비용이 있다. 그래서 "작은 호출 여러 번보다 큰 데이터 한 번이 낫지 않나"라는 생각은 맞다. 다만 비싼 부분은 이미 한 번에 보내고 있고, 실제 병목은 다른 곳에 있다.

**1. 큰 데이터는 이미 한 번에 보낸다.**
정점 1,380바이트는 앱을 시작할 때 `glBufferData` 한 번으로 GPU에 올리고, 프레임마다 다시 보내지 않는다.
`ByteBuffer.allocateDirect`를 쓰는 이유도 같다. 일반 `FloatArray`는 JVM 힙에 있어서 GC가 위치를 옮길 수 있다. Direct buffer는 JVM 힙 밖의 네이티브 메모리라서, JNI 경계에서 복사하지 않고 주소를 그대로 넘길 수 있다.

**2. 매 프레임 호출은 몇 번뿐이다.**
이 앱의 `onDrawFrame`은 GL 호출 5번(`glClear`, `glUseProgram`, `glBindVertexArray`, `glDrawArrays` 2번)이다. JNI 호출 한 번은 대략 수십 나노초 수준이어서, 60fps 기준 프레임 예산 16.6ms에 비하면 무시할 수 있다.

**3. 드라이버→GPU 구간은 이미 묶어서 보낸다.**
GL 호출 하나마다 GPU로 가지 않는다. 드라이버가 명령 버퍼에 쌓았다가 `eglSwapBuffers` 같은 시점에 커널로 한 번에 제출한다. "한 번에 내려가는" 구조는 이 구간에 있다.

**4. 진짜 비용은 draw call마다의 드라이버 작업이다.**
상태 검사, 바인딩 처리 같은 일이다. 그래서 그래픽스에서는 **draw call 수**를 줄인다.

| 기법 | 내용 |
|---|---|
| 데이터 합치기 | 여러 도형을 한 VBO에 모은다. 이 앱도 삼각형과 원을 한 VBO에 넣었다. |
| 인스턴싱 | `glDrawArraysInstanced`로 같은 도형 1,000개를 호출 한 번에 그린다. |
| 텍스처 아틀라스 | 여러 이미지를 텍스처 한 장으로 합쳐 바인딩 변경을 줄인다. |

**5. JNI 횟수가 정말 문제라면** 렌더 루프 전체를 C++(NDK)로 옮긴다. 그러면 프레임당 JNI 호출이 한 번이 된다.
Vulkan은 이 생각을 더 밀고 간 API다. 개발자가 명령 버퍼를 직접 기록하고 재사용해서 한 번에 제출한다.

## 정리

- GL 호출은 JNI → Android 진입점(`libGLESv2.so`) → 제조사 드라이버(UMD) → 커널 드라이버(KMD) → GPU 순서로 내려간다.
- 드라이버는 기기의 `/vendor`에 미리 있고, 앱에는 들어 있지 않다.
- 큰 데이터는 이미 한 번에 올리고, 드라이버도 명령을 묶어 제출한다. 줄여야 할 것은 JNI 횟수보다 draw call 수다.
