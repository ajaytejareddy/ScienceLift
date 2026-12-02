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
