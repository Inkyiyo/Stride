package com.stride.location.util;

/**
 * Utilities for detecting Root (su) and LSPosed / Xposed module status.
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000\u001e\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\u0010\u000e\n\u0002\b\u0004\b\u00c6\u0002\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002J\u0006\u0010\u0003\u001a\u00020\u0004J\u001a\u0010\u0005\u001a\u000e\u0012\u0004\u0012\u00020\u0004\u0012\u0004\u0012\u00020\u00070\u00062\u0006\u0010\b\u001a\u00020\u0007J\u0006\u0010\t\u001a\u00020\u0004J\b\u0010\n\u001a\u00020\u0004H\u0007\u00a8\u0006\u000b"}, d2 = {"Lcom/stride/location/util/RootUtils;", "", "()V", "checkRootAccess", "", "execRootCommand", "Lkotlin/Pair;", "", "command", "hasSuBinary", "isXposedModuleActive", "app_release"})
public final class RootUtils {
    @org.jetbrains.annotations.NotNull()
    public static final com.stride.location.util.RootUtils INSTANCE = null;
    
    private RootUtils() {
        super();
    }
    
    /**
     * Hooked by [com.stride.location.xposed.StrideXposedHook] to return true when
     * Stride's Xposed/LSPosed module is active in the current process.
     */
    @kotlin.jvm.JvmStatic()
    public static final boolean isXposedModuleActive() {
        return false;
    }
    
    public final boolean hasSuBinary() {
        return false;
    }
    
    public final boolean checkRootAccess() {
        return false;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final kotlin.Pair<java.lang.Boolean, java.lang.String> execRootCommand(@org.jetbrains.annotations.NotNull()
    java.lang.String command) {
        return null;
    }
}