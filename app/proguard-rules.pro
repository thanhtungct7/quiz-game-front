# ============================================================================
# 1. KHỬ NHẬT KÝ LOGCAT TRÊN BẢN RELEASE (CHỐNG RÒ RỈ DỮ LIỆU NHẠY CẢM)
# ============================================================================
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}

# Ẩn thông tin tên tệp nguồn và số dòng trong Stacktrace
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable

# ============================================================================
# 2. GIỮ LẠI CÁC LỚP DATA MODEL (KOTLINX.SERIALIZATION & RETROFIT)
# ============================================================================
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Giữ nguyên các DTO serialize/deserialize với Backend
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep class com.kma.quiz_game.data.remote.dto.** { *; }

# ============================================================================
# 3. GIỮ LẠI ROOM DATABASE
# ============================================================================
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Entity class * { *; }

# ============================================================================
# 4. GIỮ LẠI THƯ VIỆN ĐỒ HỌA LIBGDX & NATIVE JNI
# ============================================================================
-keepclassmembers class * {
    native <methods>;
}
-keep class com.badlogic.gdx.** { *; }
-keep enum com.badlogic.gdx.** { *; }
