# Gson читает DTO через reflection; сохраняются только имена транспортных моделей.
-keep class ru.mirea.fitness.android.model.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn javax.annotation.**
