# ScienceLift Release R8 / ProGuard Hardening Rules

# Preserve line numbers for Play Console mapping.txt crash deobfuscation
# while hiding original Kotlin source file names.
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# Preserve @Keep annotated classes and members (used by Firestore models)
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve Firestore data models deserialized via reflection
-keepclassmembers class com.example.data.UserProfile { *; }
-keepclassmembers class com.example.data.PublicProfile { *; }
-keepclassmembers class com.example.data.TargetMuscleShare { *; }
-keepclassmembers class com.example.data.ExercisePrescription { *; }
-keepclassmembers class com.example.data.DayTemplate { *; }
-keepclassmembers class com.example.data.WorkoutProgram { *; }
-keepclassmembers class com.example.data.ExerciseDefinition { *; }
-keepclassmembers class com.example.data.LoggedSet { *; }
-keepclassmembers class com.example.data.LoggedExercise { *; }
-keepclassmembers class com.example.data.WorkoutSession { *; }
-keepclassmembers class com.example.data.AiRecommendation { *; }
-keepclassmembers class com.example.data.AiProgressReview { *; }
-keepclassmembers class com.example.data.SocialPost { *; }
-keepclassmembers class com.example.data.SocialComment { *; }
-keepclassmembers class com.example.data.ClientAppConfig { *; }
-keepclassmembers class com.example.data.BodyWeightEntry { *; }

# Preserve Firebase App Check (provider factories, internal token storage/exchange, and registrars).
# firebase-appcheck / recaptcha / playintegrity artifacts do not bundle consumer R8 keep rules,
# so AGP 9 R8 Full Mode otherwise strips/unboxes internal App Check classes and breaks release tokens.
-keep class com.google.firebase.appcheck.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep class com.google.android.recaptcha.** { *; }
-keep class com.google.android.play.core.integrity.** { *; }
-keep class com.google.firebase.ai.** { *; }

# Preserve enum reflection helpers used by safeValueOf and SDKs
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Strip verbose and debug logs in release builds so tokens/payloads never reach logcat
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
