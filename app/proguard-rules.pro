# Keep ML Kit GenAI Speech Recognition
-keep class com.google.mlkit.genai.** { *; }
-dontwarn com.google.mlkit.genai.**

# Keep kotlinx.serialization models & generated serializers
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.brightcue.teleprompter.data.model.**$$serializer { *; }
-keepclassmembers class com.brightcue.teleprompter.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.brightcue.teleprompter.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep DataStore preferences
-keep class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { *; }
