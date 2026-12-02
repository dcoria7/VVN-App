# kotlinx.serialization resolves generated serializers via reflection on the Companion
# field. R8 must preserve their names and members.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class com.clicklocal.vvn.** {
    *** Companion;
}
-keepclasseswithmembers class com.clicklocal.vvn.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.clicklocal.vvn.**$$serializer { *; }

# MapLibre uses JNI and loads classes by name from native code.
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**
