# CapsuleOS R8 rules
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**

# Keep kotlinx.serialization DTOs, Companions, and generated serializers under R8 full mode
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,InnerClasses,EnclosingMethod,Signature
-keep @kotlinx.serialization.Serializable class com.raf.capsuleos.** { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.raf.capsuleos.** {
    static ** Companion;
    public static ** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.raf.capsuleos.**$$serializer { *; }
-keepclassmembers class com.raf.capsuleos.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
