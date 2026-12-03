# apksig looks up JCA algorithms by name only; nothing reflective to keep beyond the defaults.
-dontwarn javax.annotation.**

# ShizukuBridge calls Shizuku.newProcess (private since Shizuku 13) by reflection.
-keep class rikka.shizuku.Shizuku { *; }
-keep class rikka.shizuku.ShizukuRemoteProcess { *; }
