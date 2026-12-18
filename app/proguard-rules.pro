# Proguard rules for Camelo Browser
-keepattributes *Annotation*

# Preserve JNI bridge for brave/adblock-rust
-keep class com.camelo.browser.privacy.brave.BraveAdblockNative {
    native <methods>;
}

