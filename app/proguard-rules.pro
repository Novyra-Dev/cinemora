# kotlinx.serialization (keeps generated serializers for @Serializable classes)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class org.cinemora.**$$serializer { *; }
-keepclassmembers class org.cinemora.** { *** Companion; }
-keepclasseswithmembers class org.cinemora.** { kotlinx.serialization.KSerializer serializer(...); }
# Room enums are stored by name in the database and in backups
-keepclassmembers enum org.cinemora.core.database.** { *; }
