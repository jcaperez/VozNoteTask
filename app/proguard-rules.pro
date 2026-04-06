# Retrofit
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.voznote.app.data.remote.** { *; }

# Kotlinx Serialization
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.voznote.app.**$$serializer { *; }
-keepclassmembers class com.voznote.app.** { *** Companion; }
-keepclasseswithmembers class com.voznote.app.** { kotlinx.serialization.KSerializer serializer(...); }
