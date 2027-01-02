# Versione computer: i nomi del codice diventano sigle. Non toglie e non riscrive niente, rinomina soltanto.
-dontshrink
-dontoptimize
-dontwarn
-dontnote
-ignorewarnings
-keeppackagenames **
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions
-keep public class it.pepperaw.Computer { public static void main(java.lang.String[]); }
-keep class it.pepperaw.Aggiornatore { public static void main(java.lang.String[]); }
# il motore C++ trova queste per nome
-keepclasseswithmembers,includedescriptorclasses class * { native <methods>; }
-keep class android.graphics.Bitmap { int w; int h; int[] px; }
# schermate e servizi si creano da soli, senza argomenti
-keepclassmembers class * { <init>(); }
-keepclassmembers enum * { public static **[] values(); public static ** valueOf(java.lang.String); }
# le schermate si riconoscono dal nome
-keepnames class * extends android.app.Activity
