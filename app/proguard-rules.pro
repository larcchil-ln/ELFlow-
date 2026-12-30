# Keep MediaPipe Tasks Vision native callbacks and protobuf messages intact under R8
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**

# Keep CameraX reflective providers
-keep class androidx.camera.** { *; }

# Keep Media3 ExoPlayer extractors and codecs
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
