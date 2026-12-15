# Keep Jetpack Compose and Hilt generated classes
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# Serialization and network clients loaded/reflectively used at runtime
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep class kotlinx.serialization.** { *; }
-keep class io.github.jan.supabase.** { *; }
-keep class io.ktor.client.engine.cio.** { *; }
-keep class io.ktor.** { *; }
-dontwarn java.lang.management.**
-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn org.slf4j.**
