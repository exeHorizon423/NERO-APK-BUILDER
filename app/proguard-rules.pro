# Add project specific ProGuard rules here.
-keep class com.nero.apkbuilder.data.github.dto.** { *; }
-keep class com.nero.apkbuilder.data.local.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn okhttp3.**
-dontwarn retrofit2.**
