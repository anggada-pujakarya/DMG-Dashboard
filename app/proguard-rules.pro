# kotlinx.serialization: keep generated serializers of app models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class net.pujakarya.dmgdashboard.**$$serializer { *; }
-keepclassmembers class net.pujakarya.dmgdashboard.** {
    *** Companion;
}
-keepclasseswithmembers class net.pujakarya.dmgdashboard.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
