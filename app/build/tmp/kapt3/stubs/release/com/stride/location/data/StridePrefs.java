package com.stride.location.data;

/**
 * Manages user settings and LSPosed/Xposed shared state preferences.
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000N\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0010\u0006\n\u0002\b\u0003\n\u0002\u0010\u0007\n\u0002\b\u0004\n\u0002\u0010\t\n\u0000\n\u0002\u0010\b\n\u0002\b\u0003\u0018\u00002\u00020\u0001B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\u0006\u0010\b\u001a\u00020\tJ\u0006\u0010\n\u001a\u00020\u000bJ^\u0010\f\u001a\u00020\t2\u0006\u0010\r\u001a\u00020\u000e2\u0006\u0010\u000f\u001a\u00020\u000e2\u0006\u0010\u0010\u001a\u00020\u00112\u0006\u0010\u0012\u001a\u00020\u00112\u0006\u0010\u0013\u001a\u00020\u00112\u0006\u0010\u0014\u001a\u00020\u00152\u0006\u0010\u0016\u001a\u00020\u00152\u0006\u0010\u0017\u001a\u00020\u00152\u0006\u0010\u0018\u001a\u00020\u000e2\u0006\u0010\u0019\u001a\u00020\u001a2\u0006\u0010\u001b\u001a\u00020\u001cJ\u000e\u0010\u001d\u001a\u00020\t2\u0006\u0010\u001e\u001a\u00020\u000bR\u000e\u0010\u0005\u001a\u00020\u0006X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0007\u001a\u00020\u00068\u0002X\u0083\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001f"}, d2 = {"Lcom/stride/location/data/StridePrefs;", "", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "appPrefs", "Landroid/content/SharedPreferences;", "hookPrefs", "clearHookState", "", "loadConfig", "Lcom/stride/location/engine/SimulationConfig;", "publishHookState", "active", "", "rootMode", "wgsLat", "", "wgsLng", "altitude", "speed", "", "bearing", "accuracy", "cadenceEnabled", "totalSteps", "", "cadenceSpm", "", "saveConfig", "config", "app_release"})
public final class StridePrefs {
    @org.jetbrains.annotations.NotNull()
    private final android.content.SharedPreferences appPrefs = null;
    
    /**
     * World-readable SharedPreferences used by LSPosed's New XSharedPreferences (API 93+).
     * Falls back to MODE_PRIVATE if the device does not have LSPosed's world-readable hook active.
     */
    @android.annotation.SuppressLint(value = {"WorldReadableFiles"})
    @org.jetbrains.annotations.NotNull()
    private final android.content.SharedPreferences hookPrefs = null;
    
    public StridePrefs(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.SimulationConfig loadConfig() {
        return null;
    }
    
    public final void saveConfig(@org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationConfig config) {
    }
    
    public final void publishHookState(boolean active, boolean rootMode, double wgsLat, double wgsLng, double altitude, float speed, float bearing, float accuracy, boolean cadenceEnabled, long totalSteps, int cadenceSpm) {
    }
    
    public final void clearHookState() {
    }
}