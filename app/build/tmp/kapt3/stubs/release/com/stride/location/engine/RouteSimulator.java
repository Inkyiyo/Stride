package com.stride.location.engine;

/**
 * Pure Kotlin route & physics simulator supporting:
 * 1. Smoothly fluctuating speed within [minSpeedMps, maxSpeedMps]
 * 2. Smooth small-amplitude random lateral drift perpendicular to route heading
 * 3. Realistic step cadence (steps/min) and cumulative step counting
 * 4. ONCE, LOOP, and PING_PONG route playback with seek & pause/resume
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000Z\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0006\n\u0000\n\u0002\u0010\u0013\n\u0002\b\u0006\n\u0002\u0010\u000b\n\u0002\b\f\n\u0002\u0010\t\n\u0000\n\u0002\u0018\u0002\n\u0002\u0010\u0007\n\u0002\b\u0005\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0005\u0018\u00002\u00020\u0001:\u00011B%\u0012\f\u0010\u0002\u001a\b\u0012\u0004\u0012\u00020\u00040\u0003\u0012\u0006\u0010\u0005\u001a\u00020\u0006\u0012\b\b\u0002\u0010\u0007\u001a\u00020\b\u00a2\u0006\u0002\u0010\tJ\"\u0010\"\u001a\u0014\u0012\u0004\u0012\u00020\u000b\u0012\u0004\u0012\u00020\u000b\u0012\u0004\u0012\u00020$0#2\u0006\u0010%\u001a\u00020\u000bH\u0002J\u0018\u0010&\u001a\u00020\u000b2\u0006\u0010\'\u001a\u00020\u000b2\u0006\u0010(\u001a\u00020\u000bH\u0002J\u000e\u0010)\u001a\u00020*2\u0006\u0010+\u001a\u00020$J\u000e\u0010,\u001a\u00020-2\u0006\u0010.\u001a\u00020\u000bJ\u000e\u0010/\u001a\u00020*2\u0006\u00100\u001a\u00020\u0006R\u000e\u0010\n\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0006X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\rX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000f\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0011\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0012\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0013\u001a\u00020\u0014X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0015\u001a\u00020\u0014X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0016\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0017\u001a\b\u0012\u0004\u0012\u00020\u00040\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\bX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0018\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0019\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001a\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001b\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0011\u0010\u001c\u001a\u00020\u000b\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001d\u0010\u001eR\u000e\u0010\u001f\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010 \u001a\u00020!X\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u00062"}, d2 = {"Lcom/stride/location/engine/RouteSimulator;", "", "waypointsBd09", "", "Lcom/stride/location/engine/GeoPoint;", "config", "Lcom/stride/location/engine/SimulationConfig;", "random", "Lkotlin/random/Random;", "(Ljava/util/List;Lcom/stride/location/engine/SimulationConfig;Lkotlin/random/Random;)V", "cadenceTimerSec", "", "cumulativeDistances", "", "currentCadenceSpm", "currentDistanceAlongRoute", "currentDriftMeters", "currentSpeedMps", "driftChangeTimerSec", "finished", "", "forward", "fractionalSteps", "points", "speedChangeTimerSec", "targetCadenceSpm", "targetDriftMeters", "targetSpeedMps", "totalDistanceMeters", "getTotalDistanceMeters", "()D", "totalDistanceTraveled", "totalSteps", "", "interpolateAtDistance", "Lkotlin/Triple;", "", "dist", "sampleRange", "minVal", "maxVal", "seekToProgress", "", "progress", "tick", "Lcom/stride/location/engine/RouteSimulator$TickResult;", "deltaSeconds", "updateConfig", "newConfig", "TickResult", "app_release"})
public final class RouteSimulator {
    @org.jetbrains.annotations.NotNull()
    private com.stride.location.engine.SimulationConfig config;
    @org.jetbrains.annotations.NotNull()
    private final kotlin.random.Random random = null;
    @org.jetbrains.annotations.NotNull()
    private final java.util.List<com.stride.location.engine.GeoPoint> points = null;
    @org.jetbrains.annotations.NotNull()
    private final double[] cumulativeDistances = null;
    private final double totalDistanceMeters = 0.0;
    private double currentDistanceAlongRoute = 0.0;
    private double totalDistanceTraveled = 0.0;
    private boolean forward = true;
    private boolean finished = false;
    private double currentSpeedMps;
    private double targetSpeedMps;
    private double speedChangeTimerSec = 0.0;
    private double currentDriftMeters = 0.0;
    private double targetDriftMeters = 0.0;
    private double driftChangeTimerSec = 0.0;
    private double currentCadenceSpm;
    private double targetCadenceSpm;
    private double cadenceTimerSec = 0.0;
    private double fractionalSteps = 0.0;
    private long totalSteps = 0L;
    
    public RouteSimulator(@org.jetbrains.annotations.NotNull()
    java.util.List<com.stride.location.engine.GeoPoint> waypointsBd09, @org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationConfig config, @org.jetbrains.annotations.NotNull()
    kotlin.random.Random random) {
        super();
    }
    
    public final double getTotalDistanceMeters() {
        return 0.0;
    }
    
    public final void updateConfig(@org.jetbrains.annotations.NotNull()
    com.stride.location.engine.SimulationConfig newConfig) {
    }
    
    public final void seekToProgress(float progress) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.RouteSimulator.TickResult tick(double deltaSeconds) {
        return null;
    }
    
    private final kotlin.Triple<java.lang.Double, java.lang.Double, java.lang.Float> interpolateAtDistance(double dist) {
        return null;
    }
    
    private final double sampleRange(double minVal, double maxVal) {
        return 0.0;
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000<\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0007\n\u0000\n\u0002\u0010\u0006\n\u0002\b\u0005\n\u0002\u0010\b\n\u0002\b\u0002\n\u0002\u0010\t\n\u0000\n\u0002\u0010\u000b\n\u0002\b$\n\u0002\u0010\u000e\n\u0000\b\u0086\b\u0018\u00002\u00020\u0001Be\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0003\u0012\u0006\u0010\u0005\u001a\u00020\u0006\u0012\u0006\u0010\u0007\u001a\u00020\b\u0012\u0006\u0010\t\u001a\u00020\b\u0012\u0006\u0010\n\u001a\u00020\b\u0012\u0006\u0010\u000b\u001a\u00020\b\u0012\u0006\u0010\f\u001a\u00020\u0006\u0012\u0006\u0010\r\u001a\u00020\u000e\u0012\u0006\u0010\u000f\u001a\u00020\u000e\u0012\u0006\u0010\u0010\u001a\u00020\u0011\u0012\u0006\u0010\u0012\u001a\u00020\u0013\u00a2\u0006\u0002\u0010\u0014J\t\u0010\'\u001a\u00020\u0003H\u00c6\u0003J\t\u0010(\u001a\u00020\u000eH\u00c6\u0003J\t\u0010)\u001a\u00020\u0011H\u00c6\u0003J\t\u0010*\u001a\u00020\u0013H\u00c6\u0003J\t\u0010+\u001a\u00020\u0003H\u00c6\u0003J\t\u0010,\u001a\u00020\u0006H\u00c6\u0003J\t\u0010-\u001a\u00020\bH\u00c6\u0003J\t\u0010.\u001a\u00020\bH\u00c6\u0003J\t\u0010/\u001a\u00020\bH\u00c6\u0003J\t\u00100\u001a\u00020\bH\u00c6\u0003J\t\u00101\u001a\u00020\u0006H\u00c6\u0003J\t\u00102\u001a\u00020\u000eH\u00c6\u0003J\u0081\u0001\u00103\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u00032\b\b\u0002\u0010\u0005\u001a\u00020\u00062\b\b\u0002\u0010\u0007\u001a\u00020\b2\b\b\u0002\u0010\t\u001a\u00020\b2\b\b\u0002\u0010\n\u001a\u00020\b2\b\b\u0002\u0010\u000b\u001a\u00020\b2\b\b\u0002\u0010\f\u001a\u00020\u00062\b\b\u0002\u0010\r\u001a\u00020\u000e2\b\b\u0002\u0010\u000f\u001a\u00020\u000e2\b\b\u0002\u0010\u0010\u001a\u00020\u00112\b\b\u0002\u0010\u0012\u001a\u00020\u0013H\u00c6\u0001J\u0013\u00104\u001a\u00020\u00132\b\u00105\u001a\u0004\u0018\u00010\u0001H\u00d6\u0003J\t\u00106\u001a\u00020\u000eH\u00d6\u0001J\t\u00107\u001a\u000208H\u00d6\u0001R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0015\u0010\u0016R\u0011\u0010\u0005\u001a\u00020\u0006\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0017\u0010\u0018R\u0011\u0010\r\u001a\u00020\u000e\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0019\u0010\u001aR\u0011\u0010\n\u001a\u00020\b\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001b\u0010\u001cR\u0011\u0010\u0012\u001a\u00020\u0013\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001d\u0010\u001eR\u0011\u0010\t\u001a\u00020\b\u00a2\u0006\b\n\u0000\u001a\u0004\b\u001f\u0010\u001cR\u0011\u0010\f\u001a\u00020\u0006\u00a2\u0006\b\n\u0000\u001a\u0004\b \u0010\u0018R\u0011\u0010\u0007\u001a\u00020\b\u00a2\u0006\b\n\u0000\u001a\u0004\b!\u0010\u001cR\u0011\u0010\u000f\u001a\u00020\u000e\u00a2\u0006\b\n\u0000\u001a\u0004\b\"\u0010\u001aR\u0011\u0010\u000b\u001a\u00020\b\u00a2\u0006\b\n\u0000\u001a\u0004\b#\u0010\u001cR\u0011\u0010\u0010\u001a\u00020\u0011\u00a2\u0006\b\n\u0000\u001a\u0004\b$\u0010%R\u0011\u0010\u0004\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b&\u0010\u0016\u00a8\u00069"}, d2 = {"Lcom/stride/location/engine/RouteSimulator$TickResult;", "", "bdPoint", "Lcom/stride/location/engine/GeoPoint;", "wgsPoint", "bearing", "", "speedMps", "", "lateralDriftMeters", "distanceTraveledMeters", "totalDistanceMeters", "progress", "cadenceSpm", "", "stepDelta", "totalSteps", "", "finished", "", "(Lcom/stride/location/engine/GeoPoint;Lcom/stride/location/engine/GeoPoint;FDDDDFIIJZ)V", "getBdPoint", "()Lcom/stride/location/engine/GeoPoint;", "getBearing", "()F", "getCadenceSpm", "()I", "getDistanceTraveledMeters", "()D", "getFinished", "()Z", "getLateralDriftMeters", "getProgress", "getSpeedMps", "getStepDelta", "getTotalDistanceMeters", "getTotalSteps", "()J", "getWgsPoint", "component1", "component10", "component11", "component12", "component2", "component3", "component4", "component5", "component6", "component7", "component8", "component9", "copy", "equals", "other", "hashCode", "toString", "", "app_release"})
    public static final class TickResult {
        @org.jetbrains.annotations.NotNull()
        private final com.stride.location.engine.GeoPoint bdPoint = null;
        @org.jetbrains.annotations.NotNull()
        private final com.stride.location.engine.GeoPoint wgsPoint = null;
        private final float bearing = 0.0F;
        private final double speedMps = 0.0;
        private final double lateralDriftMeters = 0.0;
        private final double distanceTraveledMeters = 0.0;
        private final double totalDistanceMeters = 0.0;
        private final float progress = 0.0F;
        private final int cadenceSpm = 0;
        private final int stepDelta = 0;
        private final long totalSteps = 0L;
        private final boolean finished = false;
        
        public TickResult(@org.jetbrains.annotations.NotNull()
        com.stride.location.engine.GeoPoint bdPoint, @org.jetbrains.annotations.NotNull()
        com.stride.location.engine.GeoPoint wgsPoint, float bearing, double speedMps, double lateralDriftMeters, double distanceTraveledMeters, double totalDistanceMeters, float progress, int cadenceSpm, int stepDelta, long totalSteps, boolean finished) {
            super();
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.stride.location.engine.GeoPoint getBdPoint() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.stride.location.engine.GeoPoint getWgsPoint() {
            return null;
        }
        
        public final float getBearing() {
            return 0.0F;
        }
        
        public final double getSpeedMps() {
            return 0.0;
        }
        
        public final double getLateralDriftMeters() {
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
        
        public final int getCadenceSpm() {
            return 0;
        }
        
        public final int getStepDelta() {
            return 0;
        }
        
        public final long getTotalSteps() {
            return 0L;
        }
        
        public final boolean getFinished() {
            return false;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.stride.location.engine.GeoPoint component1() {
            return null;
        }
        
        public final int component10() {
            return 0;
        }
        
        public final long component11() {
            return 0L;
        }
        
        public final boolean component12() {
            return false;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.stride.location.engine.GeoPoint component2() {
            return null;
        }
        
        public final float component3() {
            return 0.0F;
        }
        
        public final double component4() {
            return 0.0;
        }
        
        public final double component5() {
            return 0.0;
        }
        
        public final double component6() {
            return 0.0;
        }
        
        public final double component7() {
            return 0.0;
        }
        
        public final float component8() {
            return 0.0F;
        }
        
        public final int component9() {
            return 0;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.stride.location.engine.RouteSimulator.TickResult copy(@org.jetbrains.annotations.NotNull()
        com.stride.location.engine.GeoPoint bdPoint, @org.jetbrains.annotations.NotNull()
        com.stride.location.engine.GeoPoint wgsPoint, float bearing, double speedMps, double lateralDriftMeters, double distanceTraveledMeters, double totalDistanceMeters, float progress, int cadenceSpm, int stepDelta, long totalSteps, boolean finished) {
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
}