package com.stride.location.xposed;

/**
 * Stride LSPosed / Xposed Hook Module (ROOT Mode):
 * 1. Marks Stride's RootUtils.isXposedModuleActive() as true for UI diagnostics.
 * 2. Hides mock location flags (Location.isFromMockProvider / Location.isMock) when active.
 * 3. Overrides Location coordinates in target apps with Stride's live WGS84 coordinates.
 * 4. Injects simulated step cadence (TYPE_STEP_COUNTER & TYPE_STEP_DETECTOR) into
 *   SystemSensorManager$SensorEventQueue.dispatchSensorEvent so fitness/running apps
 *   receive realistic step frequency matching Stride's simulation.
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000J\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\t\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\b\n\u0002\b\u0002\u0018\u0000 \u001d2\u00020\u0001:\u0001\u001dB\u0005\u00a2\u0006\u0002\u0010\u0002J\u0010\u0010\u000b\u001a\u00020\f2\u0006\u0010\r\u001a\u00020\u000eH\u0002J\u0010\u0010\u000f\u001a\u00020\f2\u0006\u0010\u0010\u001a\u00020\u0011H\u0016J\u0010\u0010\u0012\u001a\u00020\f2\u0006\u0010\u0010\u001a\u00020\u0011H\u0002J\u0010\u0010\u0013\u001a\u00020\f2\u0006\u0010\u0010\u001a\u00020\u0011H\u0002J\u0010\u0010\u0014\u001a\u00020\f2\u0006\u0010\u0010\u001a\u00020\u0011H\u0002J\b\u0010\u0015\u001a\u00020\u0016H\u0002J\u001a\u0010\u0017\u001a\u0004\u0018\u00010\u00182\u0006\u0010\u0019\u001a\u00020\u001a2\u0006\u0010\u001b\u001a\u00020\u001cH\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u001b\u0010\u0005\u001a\u00020\u00068BX\u0082\u0084\u0002\u00a2\u0006\f\n\u0004\b\t\u0010\n\u001a\u0004\b\u0007\u0010\b\u00a8\u0006\u001e"}, d2 = {"Lcom/stride/location/xposed/StrideXposedHook;", "Lde/robv/android/xposed/IXposedHookLoadPackage;", "()V", "lastInjectedStepCount", "", "prefs", "Lde/robv/android/xposed/XSharedPreferences;", "getPrefs", "()Lde/robv/android/xposed/XSharedPreferences;", "prefs$delegate", "Lkotlin/Lazy;", "applyPrefsToLocation", "", "loc", "Landroid/location/Location;", "handleLoadPackage", "lpparam", "Lde/robv/android/xposed/callbacks/XC_LoadPackage$LoadPackageParam;", "hookLocation", "hookSelf", "hookStepSensors", "isMockEnabled", "", "resolveSensor", "Landroid/hardware/Sensor;", "queueObj", "", "handle", "", "Companion", "app_release"})
public final class StrideXposedHook implements de.robv.android.xposed.IXposedHookLoadPackage {
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String MODULE_PACKAGE = "com.stride.location";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String HOOK_PREFS_NAME = "stride_hook_state";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_ACTIVE = "active";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_ROOT_MODE = "root_mode";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_LAT = "wgs_lat";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_LNG = "wgs_lng";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_ALTITUDE = "altitude";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_SPEED = "speed";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_BEARING = "bearing";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_ACCURACY = "accuracy";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_CADENCE_ENABLED = "cadence_enabled";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_TOTAL_STEPS = "total_steps";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_CADENCE_SPM = "cadence_spm";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String KEY_UPDATED_AT = "updated_at";
    @org.jetbrains.annotations.NotNull()
    private final kotlin.Lazy prefs$delegate = null;
    private long lastInjectedStepCount = -1L;
    @org.jetbrains.annotations.NotNull()
    public static final com.stride.location.xposed.StrideXposedHook.Companion Companion = null;
    
    public StrideXposedHook() {
        super();
    }
    
    private final de.robv.android.xposed.XSharedPreferences getPrefs() {
        return null;
    }
    
    @java.lang.Override()
    public void handleLoadPackage(@org.jetbrains.annotations.NotNull()
    de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam lpparam) {
    }
    
    private final void hookSelf(de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam lpparam) {
    }
    
    private final boolean isMockEnabled() {
        return false;
    }
    
    private final void hookLocation(de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam lpparam) {
    }
    
    private final void applyPrefsToLocation(android.location.Location loc) {
    }
    
    /**
     * Hooks SystemSensorManager$SensorEventQueue.dispatchSensorEvent(int handle, float[] values, int accuracy, long timestamp)
     * to inject Stride's simulated step counter & step detector events in ROOT mode.
     */
    private final void hookStepSensors(de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam lpparam) {
    }
    
    private final android.hardware.Sensor resolveSensor(java.lang.Object queueObj, int handle) {
        return null;
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000\u0014\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0002\b\u000e\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\r\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000f\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0011\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0012"}, d2 = {"Lcom/stride/location/xposed/StrideXposedHook$Companion;", "", "()V", "HOOK_PREFS_NAME", "", "KEY_ACCURACY", "KEY_ACTIVE", "KEY_ALTITUDE", "KEY_BEARING", "KEY_CADENCE_ENABLED", "KEY_CADENCE_SPM", "KEY_LAT", "KEY_LNG", "KEY_ROOT_MODE", "KEY_SPEED", "KEY_TOTAL_STEPS", "KEY_UPDATED_AT", "MODULE_PACKAGE", "app_release"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}