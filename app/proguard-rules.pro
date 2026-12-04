# Add project specific ProGuard rules here.

# n8n webhook DTOs (kotlinx.serialization + Retrofit), in case minify is turned on.
-keep class com.expensetracker.app.data.remote.** { *; }
-keepclassmembers class com.expensetracker.app.data.remote.** { *** Companion; }
-keepclasseswithmembers class com.expensetracker.app.data.remote.** { kotlinx.serialization.KSerializer serializer(...); }
