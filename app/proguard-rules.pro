-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# ── App model & workers ──────────────────────────────────────────────────────
-keep class com.longlove.app.model.** { *; }
-keepclassmembers class com.longlove.app.model.** { *; }
-keep class com.longlove.app.sync.WidgetSyncWorker { *; }
-keep class com.longlove.app.sync.LongLoveMessagingService { *; }
-keep class com.longlove.app.widget.** { *; }

# WorkManager creates Room's generated database implementation via reflection.
# R8 9.x can remove its no-arg constructor even though the class is retained.
-keep class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}

# ── Credential Manager / Google Sign-In ──────────────────────────────────────
-keep class androidx.credentials.** { *; }
-keepclassmembers class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keepclassmembers class com.google.android.libraries.identity.googleid.** { *; }
-keep class androidx.credentials.internal.** { *; }
-dontwarn androidx.credentials.**

# ── Firebase Auth & Google provider ──────────────────────────────────────────
-keep class com.google.firebase.auth.** { *; }
-keepclassmembers class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.FirebaseApp { *; }
-keep class com.google.firebase.FirebaseOptions { *; }

# ── Firestore & Messaging ─────────────────────────────────────────────────────
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.messaging.** { *; }

# ── Coroutines (needed for suspend/flow in release) ──────────────────────────
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keep class kotlinx.coroutines.android.** { *; }
-dontwarn kotlinx.coroutines.**

# ── Gson / Firestore deserialization (no-arg constructors) ───────────────────
-keepclassmembers class * {
    @com.google.firebase.firestore.IgnoreExtraProperties <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
}
-keepclassmembers class com.longlove.app.model.** {
    public <init>();
}

# ── Suppress known harmless warnings ─────────────────────────────────────────
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
