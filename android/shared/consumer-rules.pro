# Keep OkHttp / ZXing / Amplify models safe under R8
-keepattributes *Annotation*
-keep class com.amplify.shared.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
