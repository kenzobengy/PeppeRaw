package android.hardware.biometrics;
public class BiometricManager { public static final int BIOMETRIC_SUCCESS=0; public interface Authenticators { int BIOMETRIC_STRONG=15,BIOMETRIC_WEAK=255,DEVICE_CREDENTIAL=32768; } public int canAuthenticate(){ return 12; } public int canAuthenticate(int k){ return 12; } }
