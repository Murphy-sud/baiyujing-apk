# ---- R8 混淆与压缩配置 ----
-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'a'
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,AnnotationDefault
-keepattributes Exceptions

# 去除日志输出
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
    public static *** wtf(...);
}
-assumenosideeffects class java.io.PrintStream {
    public void println(...);
    public void print(...);
}

# 保留入口 Activity（Manifest 引用）
-keep class com.byj.app.MainActivity { *; }

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# kotlinx.serialization
-dontwarn kotlinx.serialization.**
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}

# Kotlin 协程
-dontwarn kotlinx.coroutines.**
