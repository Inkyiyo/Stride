# Keep Baidu Map SDK
-keep class com.baidu.** { *; }
-keep class vi.com.** { *; }
-dontwarn com.baidu.**

# Keep Xposed Hook entry point
-keep class com.stride.location.xposed.** { *; }
-dontwarn de.robv.android.xposed.**

# Keep Gson models
-keep class com.stride.location.data.** { *; }
