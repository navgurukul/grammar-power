# sherpa-onnx's native code reads its Kotlin config classes field by field (JNI GetFieldID):
# their names must survive R8, or the voice fails to load in release builds.
-keep class com.k2fsa.sherpa.onnx.** { *; }
