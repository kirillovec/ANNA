# DUO / Anna release shrinking rules.
# Keep BuildConfig and data models used by reflection-free JSON parsing.
-keepclassmembers class com.duo.app.BuildConfig { *;
}

# JSONObject / JSONArray are used heavily; keep constructors and methods that
# the Android runtime and our client rely on after R8.
-keep class org.json.** { *;
}

# Coroutines and AndroidX Security Crypto / Tink internals sometimes need
# annotation retention during shrinking.
-keepattributes *Annotation*
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**

# Keep ZXing core classes used for QR generation.
-keep class com.google.zxing.** { *;
}
