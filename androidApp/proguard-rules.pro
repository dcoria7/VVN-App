# kotlinx.serialization: los serializadores generados se resuelven por reflexión
# sobre el campo Companion, así que R8 no debe borrarlos ni renombrarlos.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class com.clicklocal.vvn.** {
    *** Companion;
}
-keepclasseswithmembers class com.clicklocal.vvn.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.clicklocal.vvn.**$$serializer { *; }

# MapLibre usa JNI y carga clases por nombre desde el código nativo.
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**
