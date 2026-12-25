package com.stride.location.engine;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000J\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0006\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0002\b\u0003\n\u0002\u0010\b\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0007\n\u0000\n\u0002\u0010\t\n\u0002\b,\n\u0002\u0010\u000e\n\u0000\b\u0086\b\u0018\u00002\u00020\u0001B\u009b\u0001\u0012\b\b\u0002\u0010\u0002\u001a\u00020\u0003\u0012\b\b\u0002\u0010\u0004\u001a\u00020\u0005\u0012\b\b\u0002\u0010\u0006\u001a\u00020\u0007\u0012\b\b\u0002\u0010\b\u001a\u00020\u0007\u0012\b\b\u0002\u0010\t\u001a\u00020\u0007\u0012\b\b\u0002\u0010\n\u001a\u00020\u000b\u0012\b\b\u0002\u0010\f\u001a\u00020\u0007\u0012\b\b\u0002\u0010\r\u001a\u00020\u000b\u0012\b\b\u0002\u0010\u000e\u001a\u00020\u000f\u0012\b\b\u0002\u0010\u0010\u001a\u00020\u000f\u0012\b\b\u0002\u0010\u0011\u001a\u00020\u000b\u0012\b\b\u0002\u0010\u0012\u001a\u00020\u0013\u0012\b\b\u0002\u0010\u0014\u001a\u00020\u0007\u0012\b\b\u0002\u0010\u0015\u001a\u00020\u0016\u0012\b\b\u0002\u0010\u0017\u001a\u00020\u0018\u00a2\u0006\u0002\u0010\u0019J\t\u00101\u001a\u00020\u0003H\u00c6\u0003J\t\u00102\u001a\u00020\u000fH\u00c6\u0003J\t\u00103\u001a\u00020\u000bH\u00c6\u0003J\t\u00104\u001a\u00020\u0013H\u00c6\u0003J\t\u00105\u001a\u00020\u0007H\u00c6\u0003J\t\u00106\u001a\u00020\u0016H\u00c6\u0003J\t\u00107\u001a\u00020\u0018H\u00c6\u0003J\t\u00108\u001a\u00020\u0005H\u00c6\u0003J\t\u00109\u001a\u00020\u0007H\u00c6\u0003J\t\u0010:\u001a\u00020\u0007H\u00c6\u0003J\t\u0010;\u001a\u00020\u0007H\u00c6\u0003J\t\u0010<\u001a\u00020\u000bH\u00c6\u0003J\t\u0010=\u001a\u00020\u0007H\u00c6\u0003J\t\u0010>\u001a\u00020\u000bH\u00c6\u0003J\t\u0010?\u001a\u00020\u000fH\u00c6\u0003J\u009f\u0001\u0010@\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u00052\b\b\u0002\u0010\u0006\u001a\u00020\u00072\b\b\u0002\u0010\b\u001a\u00020\u00072\b\b\u0002\u0010\t\u001a\u00020\u00072\b\b\u0002\u0010\n\u001a\u00020\u000b2\b\b\u0002\u0010\f\u001a\u00020\u00072\b\b\u0002\u0010\r\u001a\u00020\u000b2\b\b\u0002\u0010\u000e\u001a\u00020\u000f2\b\b\u0002\u0010\u0010\u001a\u00020\u000f2\b\b\u0002\u0010\u0011\u001a\u00020\u000b2\b\b\u0002\u0010\u0012\u001a\u00020\u00132\b\b\u0002\u0010\u0014\u001a\u00020\u00072\b\b\u0002\u0010\u0015\u001a\u00020\u00162\b\b\u0002\u0010\u0017\u001a\u00020\u0018H\u00c6\u0001J\u0013\u0010A\u001a\u00020\u000b2\b\u0010B\u001a\u0004\u0018\u00010\u0001H\u00d6\u0003J\t\u0010C\u001a\u00020\u000fH\u00d6\u0001J\t\u0010D\u001a\u00020EH\u00d6\u0001R\u0011\u0010\u0015\u001a\u00020\u0016\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001a\u0010\u001bR\u0011\u0010\u0014\u001a\u00020\u0007\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001c\u0010\u001dR\u0011\u0010\r\u001a\u00020\u000b\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001e\u0010\u001fR\u0011\u0010\n\u001a\u00020\u000b\u00a2\u0006\b\n\u0000\u001a\u0004\b \u0010\u001fR\u0011\u0010\u0011\u001a\u00020\u000b\u00a2\u0006\b\n\u0000\u001a\u0004\b!\u0010\u001fR\u0011\u0010\u0012\u001a\u00020\u0013\u00a2\u0006\b\n\u0000\u001a\u0004\b\"\u0010#R\u0011\u0010\u0010\u001a\u00020\u000f\u00a2\u0006\b\n\u0000\u001a\u0004\b$\u0010%R\u0011\u0010\f\u001a\u00020\u0007\u00a2\u0006\b\n\u0000\u001a\u0004\b&\u0010\u001dR\u0011\u0010\b\u001a\u00020\u0007\u00a2\u0006\b\n\u0000\u001a\u0004\b\'\u0010\u001dR\u0011\u0010\u000e\u001a\u00020\u000f\u00a2\u0006\b\n\u0000\u001a\u0004\b(\u0010%R\u0011\u0010\u0006\u001a\u00020\u0007\u00a2\u0006\b\n\u0000\u001a\u0004\b)\u0010\u001dR\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b*\u0010+R\u0011\u0010\t\u001a\u00020\u0007\u00a2\u0006\b\n\u0000\u001a\u0004\b,\u0010\u001dR\u0011\u0010\u0004\u001a\u00020\u0005\u00a2\u0006\b\n\u0000\u001a\u0004\b-\u0010.R\u0011\u0010\u0017\u001a\u00020\u0018\u00a2\u0006\b\n\u0000\u001a\u0004\b/\u00100\u00a8\u0006F"}, d2 = {"Lcom/stride/location/engine/SimulationConfig;", "", "mode", "Lcom/stride/location/engine/SimulationMode;", "runMode", "Lcom/stride/location/engine/RunMode;", "minSpeedMps", "", "maxSpeedMps", "playbackSpeedMultiplier", "driftEnabled", "", "maxDriftMeters", "cadenceEnabled", "minCadenceSpm", "", "maxCadenceSpm", "linkCadenceToSpeed", "loopMode", "Lcom/stride/location/engine/LoopMode;", "altitudeMeters", "accuracyMeters", "", "updateIntervalMs", "", "(Lcom/stride/location/engine/SimulationMode;Lcom/stride/location/engine/RunMode;DDDZDZIIZLcom/stride/location/engine/LoopMode;DFJ)V", "getAccuracyMeters", "()F", "getAltitudeMeters", "()D", "getCadenceEnabled", "()Z", "getDriftEnabled", "getLinkCadenceToSpeed", "getLoopMode", "()Lcom/stride/location/engine/LoopMode;", "getMaxCadenceSpm", "()I", "getMaxDriftMeters", "getMaxSpeedMps", "getMinCadenceSpm", "getMinSpeedMps", "getMode", "()Lcom/stride/location/engine/SimulationMode;", "getPlaybackSpeedMultiplier", "getRunMode", "()Lcom/stride/location/engine/RunMode;", "getUpdateIntervalMs", "()J", "component1", "component10", "component11", "component12", "component13", "component14", "component15", "component2", "component3", "component4", "component5", "component6", "component7", "component8", "component9", "copy", "equals", "other", "hashCode", "toString", "", "app_release"})
public final class SimulationConfig {
    @org.jetbrains.annotations.NotNull()
    private final com.stride.location.engine.SimulationMode mode = null;
    @org.jetbrains.annotations.NotNull()
    private final com.stride.location.engine.RunMode runMode = null;
    private final double minSpeedMps = 0.0;
    private final double maxSpeedMps = 0.0;
    private final double playbackSpeedMultiplier = 0.0;
    private final boolean driftEnabled = false;
    private final double maxDriftMeters = 0.0;
    private final boolean cadenceEnabled = false;
    private final int minCadenceSpm = 0;
    private final int maxCadenceSpm = 0;
    private final boolean linkCadenceToSpeed = false;
    @org.jetbrains.annotations.NotNull()
    private final com.stride.location.engine.LoopMode loopMode = null;
    private final double altitudeMeters = 0.0;
    private final float accuracyMeters = 0.0F;
    private final long updateIntervalMs = 0L;
    
    public SimulationConfig(@org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationMode mode, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.RunMode runMode, double minSpeedMps, double maxSpeedMps, double playbackSpeedMultiplier, boolean driftEnabled, double maxDriftMeters, boolean cadenceEnabled, int minCadenceSpm, int maxCadenceSpm, boolean linkCadenceToSpeed, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.LoopMode loopMode, double altitudeMeters, float accuracyMeters, long updateIntervalMs) {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.SimulationMode getMode() {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.RunMode getRunMode() {
        return null;
    }
    
    public final double getMinSpeedMps() {
        return 0.0;
    }
    
    public final double getMaxSpeedMps() {
        return 0.0;
    }
    
    public final double getPlaybackSpeedMultiplier() {
        return 0.0;
    }
    
    public final boolean getDriftEnabled() {
        return false;
    }
    
    public final double getMaxDriftMeters() {
        return 0.0;
    }
    
    public final boolean getCadenceEnabled() {
        return false;
    }
    
    public final int getMinCadenceSpm() {
        return 0;
    }
    
    public final int getMaxCadenceSpm() {
        return 0;
    }
    
    public final boolean getLinkCadenceToSpeed() {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.LoopMode getLoopMode() {
        return null;
    }
    
    public final double getAltitudeMeters() {
        return 0.0;
    }
    
    public final float getAccuracyMeters() {
        return 0.0F;
    }
    
    public final long getUpdateIntervalMs() {
        return 0L;
    }
    
    public SimulationConfig() {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.SimulationMode component1() {
        return null;
    }
    
    public final int component10() {
        return 0;
    }
    
    public final boolean component11() {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.LoopMode component12() {
        return null;
    }
    
    public final double component13() {
        return 0.0;
    }
    
    public final float component14() {
        return 0.0F;
    }
    
    public final long component15() {
        return 0L;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.RunMode component2() {
        return null;
    }
    
    public final double component3() {
        return 0.0;
    }
    
    public final double component4() {
        return 0.0;
    }
    
    public final double component5() {
        return 0.0;
    }
    
    public final boolean component6() {
        return false;
    }
    
    public final double component7() {
        return 0.0;
    }
    
    public final boolean component8() {
        return false;
    }
    
    public final int component9() {
        return 0;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.SimulationConfig copy(@org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationMode mode, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.RunMode runMode, double minSpeedMps, double maxSpeedMps, double playbackSpeedMultiplier, boolean driftEnabled, double maxDriftMeters, boolean cadenceEnabled, int minCadenceSpm, int maxCadenceSpm, boolean linkCadenceToSpeed, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.LoopMode loopMode, double altitudeMeters, float accuracyMeters, long updateIntervalMs) {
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