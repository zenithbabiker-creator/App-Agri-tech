# Keep Room entities and Kotlinx Serialization models
-keep class sd.potato.ews.fieldapp.data.local.entity.** { *; }
-keep class sd.potato.ews.fieldapp.domain.model.** { *; }
-keep class sd.potato.ews.fieldapp.data.remote.** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class sd.potato.ews.fieldapp.** {
    *** Companion;
}
-keep class sd.potato.ews.fieldapp.data.sync.SyncWorker { *; }
