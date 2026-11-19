// File build ở cấp cao nhất, nơi bạn có thể thêm các tuỳ chọn cấu hình dùng chung cho mọi sub-project/module.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.google.services) apply false
}