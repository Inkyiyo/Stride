package com.stride.location.ui;

/**
 * Floating joystick overlay (inspired by 影梭 GoGoGo) allowing 360-degree movement
 * on top of any other app while Stride is simulating location.
 */
@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u00006\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0002\n\u0002\b\u0003\u0018\u00002\u00020\u0001:\u0001\u0012B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\u0006\u0010\u000e\u001a\u00020\u0006J\u0006\u0010\u000f\u001a\u00020\u0010J\b\u0010\u0011\u001a\u00020\u0010H\u0007R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0011\u0010\u0005\u001a\u00020\u00068F\u00a2\u0006\u0006\u001a\u0004\b\u0005\u0010\u0007R\u0010\u0010\b\u001a\u0004\u0018\u00010\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\n\u001a\u0004\u0018\u00010\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\rX\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0013"}, d2 = {"Lcom/stride/location/ui/JoystickOverlayManager;", "", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "isShowing", "", "()Z", "layoutParams", "Landroid/view/WindowManager$LayoutParams;", "rootView", "Landroid/view/View;", "windowManager", "Landroid/view/WindowManager;", "canDrawOverlays", "hide", "", "show", "JoystickPadView", "app_release"})
public final class JoystickOverlayManager {
    @org.jetbrains.annotations.NotNull()
    private final android.content.Context context = null;
    @org.jetbrains.annotations.NotNull()
    private final android.view.WindowManager windowManager = null;
    @org.jetbrains.annotations.Nullable()
    private android.view.View rootView;
    @org.jetbrains.annotations.Nullable()
    private android.view.WindowManager.LayoutParams layoutParams;
    
    public JoystickOverlayManager(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super();
    }
    
    public final boolean isShowing() {
        return false;
    }
    
    public final boolean canDrawOverlays() {
        return false;
    }
    
    @android.annotation.SuppressLint(value = {"ClickableViewAccessibility"})
    public final void show() {
    }
    
    public final void hide() {
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000J\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0010\u0007\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0010\u0002\n\u0002\b\b\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0000\b\u0002\u0018\u00002\u00020\u0001B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\u0010\u0010\u0016\u001a\u00020\u000f2\u0006\u0010\u0017\u001a\u00020\u0018H\u0014J(\u0010\u0019\u001a\u00020\u000f2\u0006\u0010\u001a\u001a\u00020\u001b2\u0006\u0010\u001c\u001a\u00020\u001b2\u0006\u0010\u001d\u001a\u00020\u001b2\u0006\u0010\u001e\u001a\u00020\u001bH\u0014J\u0010\u0010\u001f\u001a\u00020\b2\u0006\u0010 \u001a\u00020!H\u0017R\u000e\u0010\u0005\u001a\u00020\u0006X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0006X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R.\u0010\r\u001a\u0016\u0012\u0004\u0012\u00020\u000b\u0012\u0004\u0012\u00020\u000b\u0012\u0004\u0012\u00020\u000f\u0018\u00010\u000eX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0010\u0010\u0011\"\u0004\b\u0012\u0010\u0013R\u000e\u0010\u0014\u001a\u00020\u0006X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0015\u001a\u00020\u0006X\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\""}, d2 = {"Lcom/stride/location/ui/JoystickOverlayManager$JoystickPadView;", "Landroid/view/View;", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "basePaint", "Landroid/graphics/Paint;", "initialized", "", "knobPaint", "knobX", "", "knobY", "onVectorChanged", "Lkotlin/Function2;", "", "getOnVectorChanged", "()Lkotlin/jvm/functions/Function2;", "setOnVectorChanged", "(Lkotlin/jvm/functions/Function2;)V", "ringPaint", "textPaint", "onDraw", "canvas", "Landroid/graphics/Canvas;", "onSizeChanged", "w", "", "h", "oldw", "oldh", "onTouchEvent", "event", "Landroid/view/MotionEvent;", "app_release"})
    static final class JoystickPadView extends android.view.View {
        @org.jetbrains.annotations.Nullable()
        private kotlin.jvm.functions.Function2<? super java.lang.Float, ? super java.lang.Float, kotlin.Unit> onVectorChanged;
        @org.jetbrains.annotations.NotNull()
        private final android.graphics.Paint basePaint = null;
        @org.jetbrains.annotations.NotNull()
        private final android.graphics.Paint ringPaint = null;
        @org.jetbrains.annotations.NotNull()
        private final android.graphics.Paint knobPaint = null;
        @org.jetbrains.annotations.NotNull()
        private final android.graphics.Paint textPaint = null;
        private float knobX = 0.0F;
        private float knobY = 0.0F;
        private boolean initialized = false;
        
        public JoystickPadView(@org.jetbrains.annotations.NotNull()
        android.content.Context context) {
            super(null);
        }
        
        @org.jetbrains.annotations.Nullable()
        public final kotlin.jvm.functions.Function2<java.lang.Float, java.lang.Float, kotlin.Unit> getOnVectorChanged() {
            return null;
        }
        
        public final void setOnVectorChanged(@org.jetbrains.annotations.Nullable()
        kotlin.jvm.functions.Function2<? super java.lang.Float, ? super java.lang.Float, kotlin.Unit> p0) {
        }
        
        @java.lang.Override()
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        }
        
        @java.lang.Override()
        protected void onDraw(@org.jetbrains.annotations.NotNull()
        android.graphics.Canvas canvas) {
        }
        
        @java.lang.Override()
        @android.annotation.SuppressLint(value = {"ClickableViewAccessibility"})
        public boolean onTouchEvent(@org.jetbrains.annotations.NotNull()
        android.view.MotionEvent event) {
            return false;
        }
    }
}