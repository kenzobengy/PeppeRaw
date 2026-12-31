package android.view;
public class WindowManager { public Display getDefaultDisplay(){ return new Display(); } public static class LayoutParams extends ViewGroup.LayoutParams { public LayoutParams(){ super(-1,-1); } public float screenBrightness=-1; public static final int FLAG_KEEP_SCREEN_ON=128,FLAG_SECURE=8192,FLAG_FULLSCREEN=1024,SOFT_INPUT_STATE_VISIBLE=4,SOFT_INPUT_ADJUST_RESIZE=16; } }
