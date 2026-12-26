# Keep Kotlinx Serialization generated classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.aiworkflowstudio.**$$serializer { *; }
-keepclassmembers class com.aiworkflowstudio.** {
    *** Companion;
}
