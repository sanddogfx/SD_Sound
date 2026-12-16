# kotlinx.serialization ships its own consumer rules; keep our serializable models just in case.
-keep,includedescriptorclasses class com.sanddogfx.sdsound.core.**$$serializer { *; }
-keepclassmembers class com.sanddogfx.sdsound.core.** {
    *** Companion;
}
-keepclasseswithmembers class com.sanddogfx.sdsound.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
