# A conservative shrink. The engine (SmartTube's common, MediaServiceCore, its ExoPlayer fork) uses reflection (Gson,
# Retrofit) and ships unshrunk upstream, so all of it is kept whole; the libraries around it (Guava, Glide, AndroidX,
# Compose…) and Cathode's own code are shrunk. Each rule says what reaches it by reflection.
-dontobfuscate
-keepattributes Signature,Exceptions,*Annotation*,InnerClasses,EnclosingMethod
-dontwarn **

# The engine, and J2V8, which MediaServiceCore runs the service's JavaScript with.
-keep class com.liskovsoft.** { *; }
-keep class com.google.android.exoplayer2.** { *; }
-keep class com.eclipsesource.v8.** { *; }

# WorkManager and Room: workers and databases are created by name.
-keep class androidx.work.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.room.** { *; }

# Retrofit reads its interfaces' generic signatures; suspend functions need Continuation.
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-keep class kotlin.coroutines.Continuation

# Gson builds the engine's models by reflection, with TypeToken subclasses for generic types.
-keep class com.google.gson.** { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# OkHttp 3 and RxJava 2, as the engine calls them.
-keep class okhttp3.** { *; }
-keep class io.reactivex.** { *; }
