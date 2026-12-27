# Keep Kotlinx Serialization, Room, and core ARYA models safe under R8
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class kotlinx.serialization.** { *; }
-keep class com.shailesh.aryaai.core.** { *; }
-keep class com.shailesh.aryaai.security.** { *; }
-keep class com.shailesh.aryaai.memory.** { *; }
-keep class com.shailesh.aryaai.plugins.** { *; }
-keep class com.shailesh.aryaai.teacharya.** { *; }
-dontwarn okhttp3.**
