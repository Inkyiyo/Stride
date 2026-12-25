package com.stride.location.service;

/**
 * Shared state holder & command dispatcher between UI Activities, Floating Joystick,
 * and [MockLocationService].
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000P\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u0007\n\u0002\b\b\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\u000e\n\u0002\b\u0011\n\u0002\u0010\u0002\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0002\b\u000f\b\u00c6\u0002\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002J\u0015\u0010.\u001a\u00020/2\u0006\u00100\u001a\u00020\u0006H\u0000\u00a2\u0006\u0002\b1J\r\u00102\u001a\u00020/H\u0000\u00a2\u0006\u0002\b3J\u0016\u00104\u001a\u00020/2\u0006\u00105\u001a\u0002062\u0006\u00107\u001a\u00020\u000eJ,\u00108\u001a\u00020/2\u0006\u00105\u001a\u0002062\u0006\u00109\u001a\u00020\u001d2\f\u0010:\u001a\b\u0012\u0004\u0012\u00020\u00060\u00052\u0006\u0010;\u001a\u00020\u0017J\u001e\u0010<\u001a\u00020/2\u0006\u00105\u001a\u0002062\u0006\u0010=\u001a\u00020\u00062\u0006\u0010;\u001a\u00020\u0017J\u000e\u0010>\u001a\u00020/2\u0006\u00105\u001a\u000206J\u000e\u0010?\u001a\u00020/2\u0006\u00105\u001a\u000206J\u0016\u0010@\u001a\u00020/2\u0006\u00105\u001a\u0002062\u0006\u0010;\u001a\u00020\u0017J\u0016\u0010A\u001a\u00020/2\u0006\u00105\u001a\u0002062\u0006\u0010=\u001a\u00020\u0006J\u0015\u0010B\u001a\u00020/2\u0006\u0010C\u001a\u00020\bH\u0000\u00a2\u0006\u0002\bDR\u001a\u0010\u0003\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00060\u00050\u0004X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0007\u001a\b\u0012\u0004\u0012\u00020\b0\u0004X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u001d\u0010\t\u001a\u000e\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00060\u00050\n\u00a2\u0006\b\n\u0000\u001a\u0004\b\u000b\u0010\fR\u001a\u0010\r\u001a\u00020\u000eX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u000f\u0010\u0010\"\u0004\b\u0011\u0010\u0012R\u001a\u0010\u0013\u001a\u00020\u000eX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0014\u0010\u0010\"\u0004\b\u0015\u0010\u0012R\u001a\u0010\u0016\u001a\u00020\u0017X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0018\u0010\u0019\"\u0004\b\u001a\u0010\u001bR\u001a\u0010\u001c\u001a\u00020\u001dX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u001e\u0010\u001f\"\u0004\b \u0010!R \u0010\"\u001a\b\u0012\u0004\u0012\u00020\u00060\u0005X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b#\u0010$\"\u0004\b%\u0010&R\u001a\u0010\'\u001a\u00020\u0006X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b(\u0010)\"\u0004\b*\u0010+R\u0017\u0010,\u001a\b\u0012\u0004\u0012\u00020\b0\n\u00a2\u0006\b\n\u0000\u001a\u0004\b-\u0010\f\u00a8\u0006E"}, d2 = {"Lcom/stride/location/service/SimulationController;", "", "()V", "_actualTrail", "Lkotlinx/coroutines/flow/MutableStateFlow;", "", "Lcom/stride/location/engine/GeoPoint;", "_snapshot", "Lcom/stride/location/engine/SimulationSnapshot;", "actualTrail", "Lkotlinx/coroutines/flow/StateFlow;", "getActualTrail", "()Lkotlinx/coroutines/flow/StateFlow;", "joystickX", "", "getJoystickX", "()F", "setJoystickX", "(F)V", "joystickY", "getJoystickY", "setJoystickY", "pendingConfig", "Lcom/stride/location/engine/SimulationConfig;", "getPendingConfig", "()Lcom/stride/location/engine/SimulationConfig;", "setPendingConfig", "(Lcom/stride/location/engine/SimulationConfig;)V", "pendingRouteName", "", "getPendingRouteName", "()Ljava/lang/String;", "setPendingRouteName", "(Ljava/lang/String;)V", "pendingRoutePoints", "getPendingRoutePoints", "()Ljava/util/List;", "setPendingRoutePoints", "(Ljava/util/List;)V", "pendingSinglePoint", "getPendingSinglePoint", "()Lcom/stride/location/engine/GeoPoint;", "setPendingSinglePoint", "(Lcom/stride/location/engine/GeoPoint;)V", "snapshot", "getSnapshot", "appendTrailPoint", "", "point", "appendTrailPoint$app_release", "clearTrail", "clearTrail$app_release", "seekRoute", "context", "Landroid/content/Context;", "progress", "startRoute", "routeName", "bdPoints", "config", "startSinglePoint", "bdPoint", "stop", "togglePause", "updateLiveConfig", "updateSinglePoint", "updateSnapshot", "newSnapshot", "updateSnapshot$app_release", "app_release"})
public final class SimulationController {
    @org.jetbrains.annotations.NotNull()
    private static final kotlinx.coroutines.flow.MutableStateFlow<com.stride.location.engine.SimulationSnapshot> _snapshot = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlinx.coroutines.flow.StateFlow<com.stride.location.engine.SimulationSnapshot> snapshot = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlinx.coroutines.flow.MutableStateFlow<java.util.List<com.stride.location.engine.GeoPoint>> _actualTrail = null;
    @org.jetbrains.annotations.NotNull()
    private static final kotlinx.coroutines.flow.StateFlow<java.util.List<com.stride.location.engine.GeoPoint>> actualTrail = null;
    @kotlin.jvm.Volatile()
    @org.jetbrains.annotations.NotNull()
    private static volatile com.stride.location.engine.GeoPoint pendingSinglePoint;
    @kotlin.jvm.Volatile()
    @org.jetbrains.annotations.NotNull()
    private static volatile java.util.List<com.stride.location.engine.GeoPoint> pendingRoutePoints;
    @kotlin.jvm.Volatile()
    @org.jetbrains.annotations.NotNull()
    private static volatile java.lang.String pendingRouteName = "\u672a\u547d\u540d\u8def\u7ebf";
    @kotlin.jvm.Volatile()
    @org.jetbrains.annotations.NotNull()
    private static volatile com.stride.location.engine.SimulationConfig pendingConfig;
    @kotlin.jvm.Volatile()
    private static volatile float joystickX = 0.0F;
    @kotlin.jvm.Volatile()
    private static volatile float joystickY = 0.0F;
    @org.jetbrains.annotations.NotNull()
    public static final com.stride.location.service.SimulationController INSTANCE = null;
    
    private SimulationController() {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<com.stride.location.engine.SimulationSnapshot> getSnapshot() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.StateFlow<java.util.List<com.stride.location.engine.GeoPoint>> getActualTrail() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.GeoPoint getPendingSinglePoint() {
        return null;
    }
    
    public final void setPendingSinglePoint(@org.jetbrains.annotations.NotNull()
    com.stride.location.engine.GeoPoint p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.stride.location.engine.GeoPoint> getPendingRoutePoints() {
        return null;
    }
    
    public final void setPendingRoutePoints(@org.jetbrains.annotations.NotNull()
    java.util.List<com.stride.location.engine.GeoPoint> p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getPendingRouteName() {
        return null;
    }
    
    public final void setPendingRouteName(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.SimulationConfig getPendingConfig() {
        return null;
    }
    
    public final void setPendingConfig(@org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationConfig p0) {
    }
    
    public final float getJoystickX() {
        return 0.0F;
    }
    
    public final void setJoystickX(float p0) {
    }
    
    public final float getJoystickY() {
        return 0.0F;
    }
    
    public final void setJoystickY(float p0) {
    }
    
    public final void updateSnapshot$app_release(@org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationSnapshot newSnapshot) {
    }
    
    public final void appendTrailPoint$app_release(@org.jetbrains.annotations.NotNull()
    com.stride.location.engine.GeoPoint point) {
    }
    
    public final void clearTrail$app_release() {
    }
    
    public final void startSinglePoint(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.GeoPoint bdPoint, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationConfig config) {
    }
    
    public final void startRoute(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    java.lang.String routeName, @org.jetbrains.annotations.NotNull()
    java.util.List<com.stride.location.engine.GeoPoint> bdPoints, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationConfig config) {
    }
    
    public final void updateSinglePoint(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.GeoPoint bdPoint) {
    }
    
    public final void updateLiveConfig(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationConfig config) {
    }
    
    public final void togglePause(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
    }
    
    public final void seekRoute(@org.jetbrains.annotations.NotNull()
    android.content.Context context, float progress) {
    }
    
    public final void stop(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
    }
}