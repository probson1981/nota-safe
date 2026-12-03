# Regras de preservacao para builds release com R8/ProGuard
-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <init>(...);
}

# Remove chamadas de log em builds de producao
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int i(...);
    public static int w(...);
    public static int d(...);
}
