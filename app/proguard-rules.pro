# Keep Kotlinx Serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.example.liteboost.**$$serializer { *; }
-keepclassmembers class com.example.liteboost.** { *** Companion; }

# Keep Shizuku UserService & AIDL stub instantiated by Shizuku process
-keep class com.example.liteboost.data.shizuku.LiteBoostShellUserService { *; }
-keep class com.example.liteboost.ILiteBoostShellService** { *; }
