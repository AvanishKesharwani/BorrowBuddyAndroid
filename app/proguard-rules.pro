# Kotlinx Serialization & R8 safety rules
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.iiitnr.borrowbuddy.model.**$$serializer { *; }
-keepclassmembers class com.iiitnr.borrowbuddy.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.iiitnr.borrowbuddy.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.iiitnr.borrowbuddy.*Route* { *; }
-keep,includedescriptorclasses class com.iiitnr.borrowbuddy.*Route*$$serializer { *; }
-keepclassmembers class com.iiitnr.borrowbuddy.*Route* {
    *** Companion;
}
