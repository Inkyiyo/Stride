package com.stride.location.service;

/**
 * Core foreground service driving:
 * - Single-point mock location (+ floating joystick movement)
 * - Route simulation playback (fluctuating speed + random lateral drift + loop modes)
 * - Step cadence simulation (ROOT / LSPosed sensor injection)
 * - Android LocationManager TestProvider injection (GPS + Network)
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000v\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0007\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0006\n\u0000\n\u0002\u0010\t\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\u0002\n\u0002\b\b\n\u0002\u0010\b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u000b\n\u0002\u0018\u0002\n\u0002\b\u0006\u0018\u0000 :2\u00020\u0001:\u0001:B\u0005\u00a2\u0006\u0002\u0010\u0002J\u0010\u0010\u0019\u001a\u00020\u001a2\u0006\u0010\u001b\u001a\u00020\u001cH\u0002J\b\u0010\u001d\u001a\u00020\u001eH\u0002J(\u0010\u001f\u001a\u00020\u001e2\u0006\u0010 \u001a\u00020\u00152\u0006\u0010!\u001a\u00020\u00152\u0006\u0010\"\u001a\u00020\u00062\u0006\u0010#\u001a\u00020\u0006H\u0002J\b\u0010$\u001a\u00020\u001eH\u0016J\b\u0010%\u001a\u00020\u001eH\u0016J\"\u0010&\u001a\u00020\'2\b\u0010(\u001a\u0004\u0018\u00010)2\u0006\u0010*\u001a\u00020\'2\u0006\u0010+\u001a\u00020\'H\u0016J\u0010\u0010,\u001a\u00020\u001e2\u0006\u0010-\u001a\u00020\u001cH\u0002J\n\u0010.\u001a\u0004\u0018\u00010\u001cH\u0002J\b\u0010/\u001a\u00020\u001eH\u0002J\b\u00100\u001a\u00020\u001eH\u0002J\b\u00101\u001a\u00020\u001eH\u0002J\b\u00102\u001a\u00020\u001eH\u0002J\b\u00103\u001a\u00020\u001eH\u0002J\u0010\u00104\u001a\u0002052\u0006\u00106\u001a\u00020\u0015H\u0002J\u0010\u00107\u001a\u0002052\u0006\u00106\u001a\u00020\u0015H\u0002J\u0010\u00108\u001a\u00020\u001e2\u0006\u00109\u001a\u000205H\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0006X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\nX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\fX\u0082.\u00a2\u0006\u0002\n\u0000R\u0010\u0010\r\u001a\u0004\u0018\u00010\u000eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000f\u001a\u00020\nX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u0011X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0012\u001a\u0004\u0018\u00010\u0013X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0014\u001a\u00020\u0015X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0016\u001a\u00020\u0017X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0018\u001a\u00020\u0017X\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006;"}, d2 = {"Lcom/stride/location/service/MockLocationService;", "Landroidx/lifecycle/LifecycleService;", "()V", "activeConfig", "Lcom/stride/location/engine/SimulationConfig;", "currentBearing", "", "currentSingleBdPoint", "Lcom/stride/location/engine/GeoPoint;", "isPaused", "", "locationManager", "Landroid/location/LocationManager;", "loopJob", "Lkotlinx/coroutines/Job;", "providersAdded", "random", "Lkotlin/random/Random$Default;", "simulator", "Lcom/stride/location/engine/RouteSimulator;", "singleFractionalSteps", "", "singleModeSteps", "", "startedAtMs", "buildNotification", "Landroid/app/Notification;", "contentText", "", "createNotificationChannel", "", "injectLocation", "wgsLat", "wgsLng", "speed", "bearing", "onCreate", "onDestroy", "onStartCommand", "", "intent", "Landroid/content/Intent;", "flags", "startId", "promoteToForeground", "statusText", "setupTestProvidersIfNeeded", "startLoop", "startRouteMode", "startSingleMode", "stopSimulation", "teardownTestProviders", "tickRoute", "Lcom/stride/location/engine/SimulationSnapshot;", "dtSec", "tickSinglePoint", "updateNotification", "snap", "Companion", "app_release"})
public final class MockLocationService extends androidx.lifecycle.LifecycleService {
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_START_SINGLE = "com.stride.location.ACTION_START_SINGLE";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_START_ROUTE = "com.stride.location.ACTION_START_ROUTE";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_UPDATE_POINT = "com.stride.location.ACTION_UPDATE_POINT";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_UPDATE_CONFIG = "com.stride.location.ACTION_UPDATE_CONFIG";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_TOGGLE_PAUSE = "com.stride.location.ACTION_TOGGLE_PAUSE";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_SEEK = "com.stride.location.ACTION_SEEK";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String ACTION_STOP = "com.stride.location.ACTION_STOP";
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String EXTRA_PROGRESS = "extra_progress";
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String CHANNEL_ID = "stride_mock_channel";
    private static final int NOTIFICATION_ID = 1001;
    private android.location.LocationManager locationManager;
    @org.jetbrains.annotations.Nullable()
    private kotlinx.coroutines.Job loopJob;
    @org.jetbrains.annotations.Nullable()
    private com.stride.location.engine.RouteSimulator simulator;
    @org.jetbrains.annotations.NotNull()
    private com.stride.location.engine.SimulationConfig activeConfig;
    @org.jetbrains.annotations.NotNull()
    private com.stride.location.engine.GeoPoint currentSingleBdPoint;
    private boolean isPaused = false;
    private long startedAtMs = 0L;
    private long singleModeSteps = 0L;
    private double singleFractionalSteps = 0.0;
    private float currentBearing = 0.0F;
    private boolean providersAdded = false;
    @org.jetbrains.annotations.NotNull()
    private final kotlin.random.Random.Default random = null;
    @org.jetbrains.annotations.NotNull()
    public static final com.stride.location.service.MockLocationService.Companion Companion = null;
    
    public MockLocationService() {
        super();
    }
    
    @java.lang.Override()
    public void onCreate() {
    }
    
    @java.lang.Override()
    public int onStartCommand(@org.jetbrains.annotations.Nullable()
    android.content.Intent intent, int flags, int startId) {
        return 0;
    }
    
    private final void startSingleMode() {
    }
    
    private final void startRouteMode() {
    }
    
    private final void startLoop() {
    }
    
    private final com.stride.location.engine.SimulationSnapshot tickSinglePoint(double dtSec) {
        return null;
    }
    
    private final com.stride.location.engine.SimulationSnapshot tickRoute(double dtSec) {
        return null;
    }
    
    private final java.lang.String setupTestProvidersIfNeeded() {
        return null;
    }
    
    private final void injectLocation(double wgsLat, double wgsLng, float speed, float bearing) {
    }
    
    private final void teardownTestProviders() {
    }
    
    private final void stopSimulation() {
    }
    
    @java.lang.Override()
    public void onDestroy() {
    }
    
    private final void createNotificationChannel() {
    }
    
    private final void promoteToForeground(java.lang.String statusText) {
    }
    
    private final void updateNotification(com.stride.location.engine.SimulationSnapshot snap) {
    }
    
    private final android.app.Notification buildNotification(java.lang.String contentText) {
        return null;
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000\u001a\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0002\b\t\n\u0002\u0010\b\n\u0000\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\r\u001a\u00020\u000eX\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u000f"}, d2 = {"Lcom/stride/location/service/MockLocationService$Companion;", "", "()V", "ACTION_SEEK", "", "ACTION_START_ROUTE", "ACTION_START_SINGLE", "ACTION_STOP", "ACTION_TOGGLE_PAUSE", "ACTION_UPDATE_CONFIG", "ACTION_UPDATE_POINT", "CHANNEL_ID", "EXTRA_PROGRESS", "NOTIFICATION_ID", "", "app_release"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}