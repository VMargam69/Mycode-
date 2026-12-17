# PatchForge IDE — Stage 8 Verified R8 / ProGuard Keep Rules
# Preserves C++17 JNI bridges, Sora Editor internals, Kotlinx Serialization,
# Apache Commons Compress / Tukaani XZ, JSON/data models, and error/warning logs.

# 1. C++17 NDK JNI Bridge (libpatchforge_engine.so)
-keep class com.example.patchforge.engine.NativePatchEngine {
    *;
}
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# 2. Sora Editor (io.github.rosemoe:editor)
-keep class io.github.rosemoe.sora.** { *; }
-dontwarn io.github.rosemoe.sora.**

# 3. Kotlinx Serialization (annotations, serializers, companions)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.patchforge.**$$serializer { *; }
-keepclassmembers class com.example.patchforge.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.patchforge.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn kotlinx.serialization.**

# 4. Apache Commons Compress & Tukaani XZ (.tar.xz / .tar.gz / .zip toolchains)
-keep class org.apache.commons.compress.** { *; }
-keep class org.tukaani.xz.** { *; }
-dontwarn org.apache.commons.compress.**
-dontwarn org.tukaani.xz.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.**
-dontwarn org.osgi.**
-dontwarn javax.naming.**
-dontwarn java.lang.invoke.**

# 5. PatchForge Workspace, CI, Live GitHub, Release & Workflow Pack Data Models
-keep class com.example.patchforge.workspace.** { *; }
-keep class com.example.patchforge.github.** { *; }
-keep class com.example.patchforge.github.live.** { *; }
-keep class com.example.patchforge.workflows.** { *; }
-keep class com.example.patchforge.plugin.** { *; }
-keep class com.example.patchforge.release.** { *; }
-keep class com.example.patchforge.autopilot.** { *; }
-keep class com.example.patchforge.guide.** { *; }
-keep class com.example.patchforge.svg.** { *; }
-keep class com.example.patchforge.splash.** { *; }
-keep class com.example.patchforge.extplugins.** { *; }
-keep class com.example.patchforge.terminal.** { *; }
-keep class com.example.patchforge.security.** { *; }
-keep class com.example.patchforge.webpreview.** { *; }
-keep class com.example.patchforge.smarteditor.** { *; }
-keep class com.example.patchforge.lsp.** { *; }
-keep class com.example.patchforge.parser.** { *; }
-keep class com.example.patchforge.engine.** { *; }
-keep class com.example.patchforge.alpine.** { *; }
-keep class com.example.patchforge.remote.** { *; }
-keep class com.example.patchforge.extplugins.acode.** { *; }
-keep class com.example.patchforge.autopilot.guided.** { *; }
-keep class com.example.patchforge.composepreview.** { *; }
-keep class com.example.patchforge.theme.** { *; }
-keep class com.example.patchforge.settings.** { *; }
-keep class com.example.patchforge.plugin.directbuild.** { *; }
-keep class com.example.patchforge.github.sync.** { *; }
-keep class com.example.patchforge.perfaudit.** { *; }
-keep class com.example.patchforge.session.** { *; }
-keep class com.example.patchforge.provider.** { *; }

# 5b. Stage 14 Native FTP/FTPS (Apache Commons Net) & SFTP (mwiede/jsch)
-keep class org.apache.commons.net.** { *; }
-keep class com.jcraft.jsch.** { *; }
-dontwarn org.apache.commons.net.**
-dontwarn com.jcraft.jsch.**
-dontwarn org.ietf.jgss.**
-dontwarn org.bouncycastle.**
-dontwarn com.jcraft.jzlib.**
-dontwarn org.slf4j.**
-dontwarn net.i2p.crypto.**
-dontwarn com.kohlschutter.junixsocket.**
-dontwarn com.sun.jna.**

# 6. Keep @JavascriptInterface methods for Sandboxed External Web Tool Plugins
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# 7. Keep Log.e & Log.w intact for Logcat diagnostics and retain stacktrace line info
-keepattributes SourceFile,LineNumberTable
-keepclassmembers class android.util.Log {
    public static int e(...);
    public static int w(...);
}
