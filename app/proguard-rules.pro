# Keep kotlinx.serialization models & companion serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ghtowing.tracker.data.**$$serializer { *; }
-keepclassmembers class com.ghtowing.tracker.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.ghtowing.tracker.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.ghtowing.tracker.data.** { *; }
