plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.l2hyunwoo.graphics.week1"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.l2hyunwoo.graphics.week1"
        minSdk = 24 // OpenGL ES 3.2 API level
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}
