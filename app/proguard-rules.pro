# NoteForge ProGuard and R8 Rules

-keep class com.noteforge.app.data.** { *; }
-keep class com.google.android.material.** { *; }
-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature
-keepclassmembers enum * { *; }
