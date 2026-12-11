# JNI entry points are looked up by name.
-keep class com.beatlab.app.audio.NativeEngine { *; }
-keepclasseswithmembernames class * { native <methods>; }

# Project files and mission JSON are read with kotlinx.serialization.
-keepattributes *Annotation*, InnerClasses, Signature
-keep class com.beatlab.app.model.** { *; }
