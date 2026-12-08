# Room
-keep class com.droidramlab.data.db.** { *; }

# JNI
-keepclasseswithmembernames class com.droidramlab.runtime.NativeBridge {
    native <methods>;
}
