package com.stride.location.util;

/**
 * Standard GPX 1.1 import & export utility (compatible with GoGoGo / 影梭 and standard GPS tracks).
 * GPX files store WGS84 coordinates; Stride automatically converts between WGS84 and BD09.
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000,\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\b\u00c6\u0002\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002J\u001c\u0010\u0003\u001a\u00020\u00042\u0006\u0010\u0005\u001a\u00020\u00042\f\u0010\u0006\u001a\b\u0012\u0004\u0012\u00020\b0\u0007J \u0010\t\u001a\u0014\u0012\u0004\u0012\u00020\u0004\u0012\n\u0012\b\u0012\u0004\u0012\u00020\b0\u00070\n2\u0006\u0010\u000b\u001a\u00020\u0004J \u0010\f\u001a\u0014\u0012\u0004\u0012\u00020\u0004\u0012\n\u0012\b\u0012\u0004\u0012\u00020\b0\u00070\n2\u0006\u0010\r\u001a\u00020\u000e\u00a8\u0006\u000f"}, d2 = {"Lcom/stride/location/util/GpxUtils;", "", "()V", "exportToGpx", "", "routeName", "bd09Points", "", "Lcom/stride/location/engine/GeoPoint;", "parseGpxStringToBd09", "Lkotlin/Pair;", "gpxXml", "parseGpxToBd09", "input", "Ljava/io/InputStream;", "app_release"})
public final class GpxUtils {
    @org.jetbrains.annotations.NotNull()
    public static final com.stride.location.util.GpxUtils INSTANCE = null;
    
    private GpxUtils() {
        super();
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String exportToGpx(@org.jetbrains.annotations.NotNull()
    java.lang.String routeName, @org.jetbrains.annotations.NotNull()
    java.util.List<com.stride.location.engine.GeoPoint> bd09Points) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlin.Pair<java.lang.String, java.util.List<com.stride.location.engine.GeoPoint>> parseGpxToBd09(@org.jetbrains.annotations.NotNull()
    java.io.InputStream input) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlin.Pair<java.lang.String, java.util.List<com.stride.location.engine.GeoPoint>> parseGpxStringToBd09(@org.jetbrains.annotations.NotNull()
    java.lang.String gpxXml) {
        return null;
    }
}