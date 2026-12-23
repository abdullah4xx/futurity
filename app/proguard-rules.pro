# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# --- Futurity ------------------------------------------------------------------------------
# Readable names: the app speaks JSON to its own workers, and a release stack trace should still
# say which class it came from.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# Bouncy Castle's lightweight API is called directly from FuturityCipher, so R8 keeps exactly the
# generators, digests and parameters it reaches and drops the rest, which is most of the library
# (the post-quantum tables alone are megabytes). The optional JCE providers are not used.
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**

# Classes that only exist on other runtimes: the annotations are compile-time only, and OkHttp's
# optional Conscrypt and OpenJSSE platforms are not on Android. They are referenced, never loaded.
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
