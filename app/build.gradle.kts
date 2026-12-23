import java.security.KeyStore
import java.security.MessageDigest
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

// Firebase đọc cấu hình project từ google-services.json, tải từ Firebase console về thư mục
// này. Thiếu file đó app vẫn build và chạy được, chỉ là tắt push notification -- xem
// PushRepository.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// --- Thư viện native của libGDX -----------------------------------------------
//
// Các artifact natives của `gdx-platform` chỉ là jar thường chứa trần một `libgdx.so`, ABI nằm
// trong classifier chứ không ở đâu khác, nên AGP không đóng gói được chúng ở dạng nguyên bản.
// Chúng được kéo về qua một configuration riêng và bày ra thành `<abi>/libgdx.so`, rồi khai báo
// thư mục đó làm source directory jniLibs ở dưới.
val gdxAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64")

val gdxNatives: Configuration by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

// Phân giải thành File thuần: AGP 9 không nhận Provider trong SourceSet API, vì nó không
// phân biệt được thư mục sinh tự động với thư mục sửa tay. Dù sao đường dẫn này cũng tĩnh;
// chính `preBuild` bên dưới mới là thứ bảo đảm thư mục đã đầy trước khi có ai đọc tới.
val gdxNativesDir: Directory = layout.buildDirectory.dir("gdxJniLibs").get()

val copyGdxNatives by tasks.registering(Sync::class) {
    into(gdxNativesDir)
    gdxAbis.forEach { abi ->
        from(provider {
            gdxNatives.files
                .filter { it.name.endsWith("natives-$abi.jar") }
                .map { zipTree(it) }
        }) {
            include("*.so")
            into(abi)
        }
    }
}

// --- Ký bản release & các hằng số bảo mật -------------------------------------------
//
// Đọc từ `duo-game-app/keystore.properties`, file KHÔNG được commit (xem .gitignore) --
// cũng chấp một biến môi trường cùng tên. Thiếu file thì bản release vẫn build được, chỉ là
// không được ký, và SignatureVerifier báo "chưa cấu hình" thay vì đóng app oan.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun keystoreProperty(name: String, fallback: String = ""): String =
    (keystoreProperties.getProperty(name) ?: System.getenv(name) ?: fallback).trim()

// SHA-256 của chứng chỉ ký, đọc thẳng từ keystore khi không điền tay `releaseSignatureSha256`:
// quên bước chép tay đó thì chốt chống repackage tắt mà không ai hay.
val releaseSignatureSha256: String = keystoreProperty("releaseSignatureSha256").ifEmpty {
    val path = keystoreProperty("storeFile")
    if (path.isEmpty()) {
        logger.warn("Chưa có keystore.properties: bản release không được ký và không kiểm tra chữ ký.")
        ""
    } else {
        val certificate = KeyStore
            .getInstance(rootProject.file(path), keystoreProperty("storePassword").toCharArray())
            .getCertificate(keystoreProperty("keyAlias"))
            ?: error("Không có alias '${keystoreProperty("keyAlias")}' trong $path")
        MessageDigest.getInstance("SHA-256").digest(certificate.encoded)
            .joinToString("") { "%02X".format(it) }
    }
}

// Host và SPKI pin của backend. Ghim *intermediate* Let's Encrypt YE1, với ISRG Root X2 làm
// pin dự phòng -- chứ không ghim leaf: leaf của ngrok/Let's Encrypt xoay vòng sau 60-90 ngày,
// ghim nó là tự khoá app ra khỏi backend của chính mình. Vẫn chặn được Burp/mitmproxy, vì CA
// của chúng không nằm trong chuỗi này.
//
// Lấy lại pin khi đổi backend:
//   openssl s_client -connect <host>:443 -servername <host> </dev/null
//     | openssl x509 -pubkey -noout
//     | openssl pkey -pubin -outform der
//     | openssl dgst -sha256 -binary
//     | openssl enc -base64
//
// Lệnh trên in pin của leaf. Pin của intermediate/root thì lấy từ `-showcerts` rồi chạy
// cùng chuỗi lệnh đó cho từng chứng chỉ trong chuỗi.
val pinnedHost = keystoreProperty("pinnedHost", "decline-backside-zoologist.ngrok-free.dev")
val certificatePins = keystoreProperty(
    "certificatePins",
    listOf(
        "sha256/brzvtCELCIZUo4sD/qPX0ccRtPsd3DY6RfmxpOU9oB4=",
        "sha256/diGVwiVYbubAI3RW4hB9xU8e/CH2GnkuvVFZE8zmgzI=",
    ).joinToString(","),
).split(",").map { it.trim() }.filter { it.isNotEmpty() }

android {
    namespace = "com.kma.quiz_game"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.kma.quiz_game"
        minSdk = 33
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // URL HTTPS công khai của đường hầm ngrok trỏ về backend dev, để máy thật vào được mà
        // không cần dùng chung Wi-Fi với máy host. Cũng phải có trong ALLOWED_HOSTS ở
        // duo-game-back/.env, không thì server trả về 400 "Invalid host header". Vì là HTTPS nên
        // không cần khai báo trong src/debug/res/xml/network_security_config.xml -- file đó chỉ mở rộng cho
        // HTTP cleartext, thứ mà nhánh dự phòng qua LAN bên dưới vẫn cần.
        //
        // Dự phòng khi offline, lúc chỗ demo không có internet: đổi chỗ hai dòng này và
        // dùng bản debug (bản release chặn hẳn HTTP). Khi đó IP
        // LAN phải có trong network_security_config.xml VÀ cả trong ALLOWED_HOSTS.
        // buildConfigField("String", "API_BASE_URL", "\"http://192.168.1.8:8000/api/v1/\"")
        buildConfigField(
            "String",
            "API_BASE_URL",
            "\"https://decline-backside-zoologist.ngrok-free.dev/api/v1/\"",
        )

        // Endpoint tải file của Firebase Storage. Nội dung lưu đường dẫn bên trong bucket
        // (vocab/images/01_0001.jpg), đọc được mà không cần đăng nhập nhờ storage rule trên vocab/**.
        buildConfigField(
            "String",
            "MEDIA_BASE_URL",
            "\"https://firebasestorage.googleapis.com/v0/b/duo-d298a.firebasestorage.app/o/\"",
        )

        // Phải khớp GOOGLE_WEB_CLIENT_ID của backend (xem duo-game-back/.env) -- GoogleSignIn
        // phát ra Google ID token có audience là OAuth client *Web* này, không phải client
        // Android, dù chính app Android là nơi yêu cầu nó.
        buildConfigField(
            "String",
            "GOOGLE_WEB_CLIENT_ID",
            "\"664465470290-b50a1e1cbkt0hm297mggnk3kno09hlvi.apps.googleusercontent.com\"",
        )

        // SHA-256 fingerprint của keystore phát hành, để SignatureVerifier đối soát tại runtime
        // (chống repackage). Lấy sau khi đã ký:
        //   keytool -printcert -jarfile app/build/outputs/apk/release/app-release.apk
        buildConfigField(
            "String",
            "RELEASE_SIGNATURE_SHA256",
            "\"$releaseSignatureSha256\"",
        )

        // Certificate pinning (MASVS-NETWORK). Danh sách rỗng = không ghim, xem NetworkModule.
        buildConfigField("String", "PINNED_HOST", "\"$pinnedHost\"")
        buildConfigField(
            "String",
            "CERTIFICATE_PINS",
            "\"${certificatePins.joinToString(",")}\"",
        )

        // RASP: emulator chỉ là *dấu hiệu*, không phải bằng chứng can thiệp -- và chặn cứng nó
        // thì không demo được chính bản release trên AVD. Root/Frida/debugger/chữ ký sai vẫn
        // đóng app. Bật lại bằng `-PblockEmulator=true` khi cần minh chứng kịch bản TC-03.
        buildConfigField(
            "boolean",
            "RASP_BLOCK_EMULATOR",
            project.findProperty("blockEmulator")?.toString() ?: "false",
        )
    }

    signingConfigs {
        // Chỉ tạo khi có keystore.properties, không thì Gradle đổ ngay ở bước cấu hình.
        if (keystoreProperty("storeFile").isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperty("storeFile"))
                storePassword = keystoreProperty("storePassword")
                keyAlias = keystoreProperty("keyAlias")
                keyPassword = keystoreProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // null khi chưa có keystore.properties: APK ra lò không ký, và chốt chữ ký tự ngắt
            // thay vì đóng app.
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    sourceSets.getByName("main").jniLibs.srcDir(gdxNativesDir.asFile)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.kotlinx.serialization.converter)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.google.play.services.auth)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.gdx.core)
    implementation(libs.gdx.backend.android)
    implementation(libs.androidx.security.crypto)
    gdxAbis.forEach { abi ->
        gdxNatives(variantOf(libs.gdx.platform) { classifier("natives-$abi") })
    }
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    
}

tasks.named("preBuild") { dependsOn(copyGdxNatives) }
