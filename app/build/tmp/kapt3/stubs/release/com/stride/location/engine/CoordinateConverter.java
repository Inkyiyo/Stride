package com.stride.location.engine;

/**
 * High-precision coordinate converter between BD09 (Baidu Map), GCJ02 (Mars),
 * and WGS84 (Android GPS / GPX), plus geodesic distance, bearing, and offset math.
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000,\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u0006\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\u0007\n\u0002\b\r\n\u0002\u0010\u000b\n\u0002\b\n\b\u00c6\u0002\u0018\u00002\u00020\u0001:\u0001%B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002J\u0016\u0010\b\u001a\u00020\t2\u0006\u0010\n\u001a\u00020\u00042\u0006\u0010\u000b\u001a\u00020\u0004J\u0016\u0010\f\u001a\u00020\t2\u0006\u0010\n\u001a\u00020\u00042\u0006\u0010\u000b\u001a\u00020\u0004J&\u0010\r\u001a\u00020\u000e2\u0006\u0010\u000f\u001a\u00020\u00042\u0006\u0010\u0010\u001a\u00020\u00042\u0006\u0010\u0011\u001a\u00020\u00042\u0006\u0010\u0012\u001a\u00020\u0004J&\u0010\u0013\u001a\u00020\u00042\u0006\u0010\u000f\u001a\u00020\u00042\u0006\u0010\u0010\u001a\u00020\u00042\u0006\u0010\u0011\u001a\u00020\u00042\u0006\u0010\u0012\u001a\u00020\u0004J\u0016\u0010\u0014\u001a\u00020\t2\u0006\u0010\u0015\u001a\u00020\u00042\u0006\u0010\u0016\u001a\u00020\u0004J\u0016\u0010\u0017\u001a\u00020\t2\u0006\u0010\u0015\u001a\u00020\u00042\u0006\u0010\u0016\u001a\u00020\u0004J&\u0010\u0018\u001a\u00020\t2\u0006\u0010\u0019\u001a\u00020\u00042\u0006\u0010\u001a\u001a\u00020\u00042\u0006\u0010\u0013\u001a\u00020\u00042\u0006\u0010\r\u001a\u00020\u0004J\u0018\u0010\u001b\u001a\u00020\u001c2\u0006\u0010\u0019\u001a\u00020\u00042\u0006\u0010\u001a\u001a\u00020\u0004H\u0002J\u0018\u0010\u001d\u001a\u00020\u00042\u0006\u0010\u001e\u001a\u00020\u00042\u0006\u0010\u001f\u001a\u00020\u0004H\u0002J\u0018\u0010 \u001a\u00020\u00042\u0006\u0010\u001e\u001a\u00020\u00042\u0006\u0010\u001f\u001a\u00020\u0004H\u0002J\u0016\u0010!\u001a\u00020\t2\u0006\u0010\"\u001a\u00020\u00042\u0006\u0010#\u001a\u00020\u0004J\u0016\u0010$\u001a\u00020\t2\u0006\u0010\"\u001a\u00020\u00042\u0006\u0010#\u001a\u00020\u0004R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006&"}, d2 = {"Lcom/stride/location/engine/CoordinateConverter;", "", "()V", "A", "", "EARTH_RADIUS_METERS", "EE", "X_PI", "bd09ToGcj02", "Lcom/stride/location/engine/CoordinateConverter$Coord;", "bdLat", "bdLng", "bd09ToWgs84", "bearingDegrees", "", "lat1", "lng1", "lat2", "lng2", "distanceMeters", "gcj02ToBd09", "gcjLat", "gcjLng", "gcj02ToWgs84", "offsetMeters", "lat", "lng", "outOfChina", "", "transformLat", "x", "y", "transformLng", "wgs84ToBd09", "wgsLat", "wgsLng", "wgs84ToGcj02", "Coord", "app_release"})
public final class CoordinateConverter {
    private static final double X_PI = 52.35987755982988;
    private static final double A = 6378245.0;
    private static final double EE = 0.006693421622965943;
    private static final double EARTH_RADIUS_METERS = 6371008.8;
    @org.jetbrains.annotations.NotNull()
    public static final com.stride.location.engine.CoordinateConverter INSTANCE = null;
    
    private CoordinateConverter() {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.CoordinateConverter.Coord bd09ToGcj02(double bdLat, double bdLng) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.CoordinateConverter.Coord gcj02ToBd09(double gcjLat, double gcjLng) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.CoordinateConverter.Coord wgs84ToGcj02(double wgsLat, double wgsLng) {
        return null;
    }
    
    /**
     * Iterative high-precision GCJ02 -> WGS84 (sub-meter accuracy).
     */
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.CoordinateConverter.Coord gcj02ToWgs84(double gcjLat, double gcjLng) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.CoordinateConverter.Coord bd09ToWgs84(double bdLat, double bdLng) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.CoordinateConverter.Coord wgs84ToBd09(double wgsLat, double wgsLng) {
        return null;
    }
    
    /**
     * Haversine great-circle distance in meters.
     */
    public final double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        return 0.0;
    }
    
    /**
     * Initial compass bearing in degrees [0, 360) from point 1 to point 2.
     */
    public final float bearingDegrees(double lat1, double lng1, double lat2, double lng2) {
        return 0.0F;
    }
    
    /**
     * Computes destination coordinate given start point, distance in meters, and compass bearing in degrees.
     */
    @org.jetbrains.annotations.NotNull()
    public final com.stride.location.engine.CoordinateConverter.Coord offsetMeters(double lat, double lng, double distanceMeters, double bearingDegrees) {
        return null;
    }
    
    private final boolean outOfChina(double lat, double lng) {
        return false;
    }
    
    private final double transformLat(double x, double y) {
        return 0.0;
    }
    
    private final double transformLng(double x, double y) {
        return 0.0;
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000&\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0006\n\u0002\b\t\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0010\b\n\u0000\n\u0002\u0010\u000e\n\u0000\b\u0086\b\u0018\u00002\u00020\u0001B\u0015\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0005J\t\u0010\t\u001a\u00020\u0003H\u00c6\u0003J\t\u0010\n\u001a\u00020\u0003H\u00c6\u0003J\u001d\u0010\u000b\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u00032\b\b\u0002\u0010\u0004\u001a\u00020\u0003H\u00c6\u0001J\u0013\u0010\f\u001a\u00020\r2\b\u0010\u000e\u001a\u0004\u0018\u00010\u0001H\u00d6\u0003J\t\u0010\u000f\u001a\u00020\u0010H\u00d6\u0001J\t\u0010\u0011\u001a\u00020\u0012H\u00d6\u0001R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0006\u0010\u0007R\u0011\u0010\u0004\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\b\u0010\u0007\u00a8\u0006\u0013"}, d2 = {"Lcom/stride/location/engine/CoordinateConverter$Coord;", "", "lat", "", "lng", "(DD)V", "getLat", "()D", "getLng", "component1", "component2", "copy", "equals", "", "other", "hashCode", "", "toString", "", "app_release"})
    public static final class Coord {
        private final double lat = 0.0;
        private final double lng = 0.0;
        
        public Coord(double lat, double lng) {
            super();
        }
        
        public final double getLat() {
            return 0.0;
        }
        
        public final double getLng() {
            return 0.0;
        }
        
        public final double component1() {
            return 0.0;
        }
        
        public final double component2() {
            return 0.0;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.stride.location.engine.CoordinateConverter.Coord copy(double lat, double lng) {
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