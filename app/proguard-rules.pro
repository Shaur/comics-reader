# Gson: DTO serialized by names via reflction
-keep class com.home.reader.api.dto.** { *; }

# Generic signatures (TypeToken в Result) — R8 clean them without it
-keepattributes Signature

# Gson internal reflection
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken