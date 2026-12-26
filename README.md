![NUE나무위키](docs/banner.svg)

# NUE나무위키

나무위키 비공식 안드로이드 뷰어. Kotlin, Jetpack Compose, WebView.

## 핵심 기능

- 나무위키 뷰어
- AI 요약
- 오프라인 저장 및 기록 저장
- 그래프 뷰

## 빌드 및 설치

### 사전 준비물

- JDK 17 이상 (21에서 확인)
- Android SDK Platform 36
- Android 8.0(API 26) 이상 기기. USB 디버깅 또는 무선 디버깅 사용

Android SDK는 `local.properties` 또는 `ANDROID_HOME`으로 지정.

```properties
sdk.dir=location of sdk
```

### 빌드

```sh
./gradlew assembleDebug
```
