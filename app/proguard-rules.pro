# Keep Firestore POJO models intact when R8 minification is enabled for release builds
-keepclassmembers class com.ubaid.queuepilot.models.** { *; }
-keep class com.ubaid.queuepilot.models.** { *; }

# Keep LiteRT / TFLite runtime JNI hooks
-keep class com.google.ai.edge.litert.** { *; }
-keep class org.tensorflow.lite.** { *; }
