package com.stride.location.engine;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000B\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\u0006\n\u0002\b\u0004\n\u0002\u0010\u0007\n\u0002\b\u0006\n\u0002\u0010\b\n\u0000\n\u0002\u0010\t\n\u0002\b5\b\u0086\b\u0018\u00002\u00020\u0001B\u00c5\u0001\u0012\b\b\u0002\u0010\u0002\u001a\u00020\u0003\u0012\b\b\u0002\u0010\u0004\u001a\u00020\u0003\u0012\b\b\u0002\u0010\u0005\u001a\u00020\u0006\u0012\b\b\u0002\u0010\u0007\u001a\u00020\b\u0012\b\b\u0002\u0010\t\u001a\u00020\n\u0012\b\b\u0002\u0010\u000b\u001a\u00020\f\u0012\b\b\u0002\u0010\r\u001a\u00020\f\u0012\b\b\u0002\u0010\u000e\u001a\u00020\f\u0012\b\b\u0002\u0010\u000f\u001a\u00020\f\u0012\b\b\u0002\u0010\u0010\u001a\u00020\u0011\u0012\b\b\u0002\u0010\u0012\u001a\u00020\f\u0012\b\b\u0002\u0010\u0013\u001a\u00020\f\u0012\b\b\u0002\u0010\u0014\u001a\u00020\f\u0012\b\b\u0002\u0010\u0015\u001a\u00020\f\u0012\b\b\u0002\u0010\u0016\u001a\u00020\u0011\u0012\b\b\u0002\u0010\u0017\u001a\u00020\u0018\u0012\b\b\u0002\u0010\u0019\u001a\u00020\u001a\u0012\b\b\u0002\u0010\u001b\u001a\u00020\u001a\u0012\n\b\u0002\u0010\u001c\u001a\u0004\u0018\u00010\n\u00a2\u0006\u0002\u0010\u001dJ\t\u00107\u001a\u00020\u0003H\u00c6\u0003J\t\u00108\u001a\u00020\u0011H\u00c6\u0003J\t\u00109\u001a\u00020\fH\u00c6\u0003J\t\u0010:\u001a\u00020\fH\u00c6\u0003J\t\u0010;\u001a\u00020\fH\u00c6\u0003J\t\u0010<\u001a\u00020\fH\u00c6\u0003J\t\u0010=\u001a\u00020\u0011H\u00c6\u0003J\t\u0010>\u001a\u00020\u0018H\u00c6\u0003J\t\u0010?\u001a\u00020\u001aH\u00c6\u0003J\t\u0010@\u001a\u00020\u001aH\u00c6\u0003J\u000b\u0010A\u001a\u0004\u0018\u00010\nH\u00c6\u0003J\t\u0010B\u001a\u00020\u0003H\u00c6\u0003J\t\u0010C\u001a\u00020\u0006H\u00c6\u0003J\t\u0010D\u001a\u00020\bH\u00c6\u0003J\t\u0010E\u001a\u00020\nH\u00c6\u0003J\t\u0010F\u001a\u00020\fH\u00c6\u0003J\t\u0010G\u001a\u00020\fH\u00c6\u0003J\t\u0010H\u001a\u00020\fH\u00c6\u0003J\t\u0010I\u001a\u00020\fH\u00c6\u0003J\u00c9\u0001\u0010J\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u00032\b\b\u0002\u0010\u0005\u001a\u00020\u00062\b\b\u0002\u0010\u0007\u001a\u00020\b2\b\b\u0002\u0010\t\u001a\u00020\n2\b\b\u0002\u0010\u000b\u001a\u00020\f2\b\b\u0002\u0010\r\u001a\u00020\f2\b\b\u0002\u0010\u000e\u001a\u00020\f2\b\b\u0002\u0010\u000f\u001a\u00020\f2\b\b\u0002\u0010\u0010\u001a\u00020\u00112\b\b\u0002\u0010\u0012\u001a\u00020\f2\b\b\u0002\u0010\u0013\u001a\u00020\f2\b\b\u0002\u0010\u0014\u001a\u00020\f2\b\b\u0002\u0010\u0015\u001a\u00020\f2\b\b\u0002\u0010\u0016\u001a\u00020\u00112\b\b\u0002\u0010\u0017\u001a\u00020\u00182\b\b\u0002\u0010\u0019\u001a\u00020\u001a2\b\b\u0002\u0010\u001b\u001a\u00020\u001a2\n\b\u0002\u0010\u001c\u001a\u0004\u0018\u00010\nH\u00c6\u0001J\u0013\u0010K\u001a\u00020\u00032\b\u0010L\u001a\u0004\u0018\u00010\u0001H\u00d6\u0003J\t\u0010M\u001a\u00020\u0018H\u00d6\u0001J\t\u0010N\u001a\u00020\nH\u00d6\u0001R\u0011\u0010\u0010\u001a\u00020\u0011\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001e\u0010\u001fR\u0011\u0010\u000b\u001a\u00020\f\u00a2\u0006\b\n\u0000\u001a\u0004\b \u0010!R\u0011\u0010\r\u001a\u00020\f\u00a2\u0006\b\n\u0000\u001a\u0004\b\"\u0010!R\u0011\u0010\u0017\u001a\u00020\u0018\u00a2\u0006\b\n\u0000\u001a\u0004\b#\u0010$R\u0011\u0010\u0013\u001a\u00020\f\u00a2\u0006\b\n\u0000\u001a\u0004\b%\u0010!R\u0011\u0010\u0012\u001a\u00020\f\u00a2\u0006\b\n\u0000\u001a\u0004\b&\u0010!R\u0011\u0010\u000e\u001a\u00020\f\u00a2\u0006\b\n\u0000\u001a\u0004\b\'\u0010!R\u0011\u0010\u000f\u001a\u00020\f\u00a2\u0006\b\n\u0000\u001a\u0004\b(\u0010!R\u0011\u0010\u0014\u001a\u00020\f\u00a2\u0006\b\n\u0000\u001a\u0004\b)\u0010!R\u0011\u0010\u001b\u001a\u00020\u001a\u00a2\u0006\b\n\u0000\u001a\u0004\b*\u0010+R\u0013\u0010\u001c\u001a\u0004\u0018\u00010\n\u00a2\u0006\b\n\u0000\u001a\u0004\b,\u0010-R\u0011\u0010\u0004\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0004\u0010.R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0002\u0010.R\u0011\u0010\u0005\u001a\u00020\u0006\u00a2\u0006\b\n\u0000\u001a\u0004\b/\u00100R\u0011\u0010\u0016\u001a\u00020\u0011\u00a2\u0006\b\n\u0000\u001a\u0004\b1\u0010\u001fR\u0011\u0010\t\u001a\u00020\n\u00a2\u0006\b\n\u0000\u001a\u0004\b2\u0010-R\u0011\u0010\u0007\u001a\u00020\b\u00a2\u0006\b\n\u0000\u001a\u0004\b3\u00104R\u0011\u0010\u0015\u001a\u00020\f\u00a2\u0006\b\n\u0000\u001a\u0004\b5\u0010!R\u0011\u0010\u0019\u001a\u00020\u001a\u00a2\u0006\b\n\u0000\u001a\u0004\b6\u0010+\u00a8\u0006O"}, d2 = {"Lcom/stride/location/engine/SimulationSnapshot;", "", "isRunning", "", "isPaused", "mode", "Lcom/stride/location/engine/SimulationMode;", "runMode", "Lcom/stride/location/engine/RunMode;", "routeName", "", "currentBdLat", "", "currentBdLng", "currentWgsLat", "currentWgsLng", "bearing", "", "currentSpeedMps", "currentDriftMeters", "distanceTraveledMeters", "totalDistanceMeters", "progress", "currentCadenceSpm", "", "totalSimulatedSteps", "", "elapsedTimeMs", "errorMessage", "(ZZLcom/stride/location/engine/SimulationMode;Lcom/stride/location/engine/RunMode;Ljava/lang/String;DDDDFDDDDFIJJLjava/lang/String;)V", "getBearing", "()F", "getCurrentBdLat", "()D", "getCurrentBdLng", "getCurrentCadenceSpm", "()I", "getCurrentDriftMeters", "getCurrentSpeedMps", "getCurrentWgsLat", "getCurrentWgsLng", "getDistanceTraveledMeters", "getElapsedTimeMs", "()J", "getErrorMessage", "()Ljava/lang/String;", "()Z", "getMode", "()Lcom/stride/location/engine/SimulationMode;", "getProgress", "getRouteName", "getRunMode", "()Lcom/stride/location/engine/RunMode;", "getTotalDistanceMeters", "getTotalSimulatedSteps", "component1", "component10", "component11", "component12", "component13", "component14", "component15", "component16", "component17", "component18", "component19", "component2", "component3", "component4", "component5", "component6", "component7", "component8", "component9", "copy", "equals", "other", "hashCode", "toString", "app_release"})
public final class SimulationSnapshot {
    private final boolean isRunning = false;
    private final boolean isPaused = false;
    @org.jetbrains.annotations.NotNull()
    private final com.stride.location.engine.SimulationMode mode = null;
    @org.jetbrains.annotations.NotNull()
    private final com.stride.location.engine.RunMode runMode = null;
    @org.jetbrains.annotations.NotNull()
    private final java.lang.String routeName = null;
    private final double currentBdLat = 0.0;
    private final double currentBdLng = 0.0;
    private final double currentWgsLat = 0.0;
    private final double currentWgsLng = 0.0;
    private final float bearing = 0.0F;
    private final double currentSpeedMps = 0.0;
    private final double currentDriftMeters = 0.0;
    private final double distanceTraveledMeters = 0.0;
    private final double totalDistanceMeters = 0.0;
    private final float progress = 0.0F;
    private final int currentCadenceSpm = 0;
    private final long totalSimulatedSteps = 0L;
    private final long elapsedTimeMs = 0L;
    @org.jetbrains.annotations.Nullable()
    private final java.lang.String errorMessage = null;
    
    public SimulationSnapshot(boolean isRunning, boolean isPaused, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationMode mode, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.RunMode runMode, @org.jetbrains.annotations.NotNull()
    java.lang.String routeName, double currentBdLat, double currentBdLng, double currentWgsLat, double currentWgsLng, float bearing, double currentSpeedMps, double currentDriftMeters, double distanceTraveledMeters, double totalDistanceMeters, float progress, int currentCadenceSpm, long totalSimulatedSteps, long elapsedTimeMs, @org.jetbrains.annotations.Nullable()
    java.lang.String errorMessage) {
        super();
    }
    
    public final boolean isRunning() {
        return false;
    }
    
    public final boolean isPaused() {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.SimulationMode getMode() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.RunMode getRunMode() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getRouteName() {
        return null;
    }
    
    public final double getCurrentBdLat() {
        return 0.0;
    }
    
    public final double getCurrentBdLng() {
        return 0.0;
    }
    
    public final double getCurrentWgsLat() {
        return 0.0;
    }
    
    public final double getCurrentWgsLng() {
        return 0.0;
    }
    
    public final float getBearing() {
        return 0.0F;
    }
    
    public final double getCurrentSpeedMps() {
        return 0.0;
    }
    
    public final double getCurrentDriftMeters() {
        return 0.0;
    }
    
    public final double getDistanceTraveledMeters() {
        return 0.0;
    }
    
    public final double getTotalDistanceMeters() {
        return 0.0;
    }
    
    public final float getProgress() {
        return 0.0F;
    }
    
    public final int getCurrentCadenceSpm() {
        return 0;
    }
    
    public final long getTotalSimulatedSteps() {
        return 0L;
    }
    
    public final long getElapsedTimeMs() {
        return 0L;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getErrorMessage() {
        return null;
    }
    
    public SimulationSnapshot() {
        super();
    }
    
    public final boolean component1() {
        return false;
    }
    
    public final float component10() {
        return 0.0F;
    }
    
    public final double component11() {
        return 0.0;
    }
    
    public final double component12() {
        return 0.0;
    }
    
    public final double component13() {
        return 0.0;
    }
    
    public final double component14() {
        return 0.0;
    }
    
    public final float component15() {
        return 0.0F;
    }
    
    public final int component16() {
        return 0;
    }
    
    public final long component17() {
        return 0L;
    }
    
    public final long component18() {
        return 0L;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String component19() {
        return null;
    }
    
    public final boolean component2() {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.SimulationMode component3() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.RunMode component4() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String component5() {
        return null;
    }
    
    public final double component6() {
        return 0.0;
    }
    
    public final double component7() {
        return 0.0;
    }
    
    public final double component8() {
        return 0.0;
    }
    
    public final double component9() {
        return 0.0;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.SimulationSnapshot copy(boolean isRunning, boolean isPaused, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationMode mode, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.RunMode runMode, @org.jetbrains.annotations.NotNull()
    java.lang.String routeName, double currentBdLat, double currentBdLng, double currentWgsLat, double currentWgsLng, float bearing, double currentSpeedMps, double currentDriftMeters, double distanceTraveledMeters, double totalDistanceMeters, float progress, int currentCadenceSpm, long totalSimulatedSteps, long elapsedTimeMs, @org.jetbrains.annotations.Nullable()
    java.lang.String errorMessage) {
        return null;
    }
    
    @java.lang.Override()
    public boolean equals(@org.jetbrains.annotations.Nullable()
    java.lang.Object other) {
        return false;
    }
    
    @java.lang.Override()
    public int hashCode() {
        return 0;
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.NotNull()
    public java.lang.String toString() {
        return null;
    }
}