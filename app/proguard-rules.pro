# FotoLuce: rende il codice Java dell'APK difficile da ricostruire (R8 rinomina tutto).
# Restano leggibili solo le parti che DEVONO avere il nome di sempre.

# Il ponte col motore C++ (JNI) lega le funzioni per nome: la classe Motore e i suoi metodi nativi non si rinominano.
-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }
-keep class it.pepperaw.Motore { *; }

# La libreria del riconoscimento (ONNX Runtime) si carica da sola: va lasciata com'è.
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**

# Meno avvisi inutili su cose che l'app non usa.
-dontwarn javax.**
-dontwarn org.slf4j.**
