import 'package:flutter/widgets.dart';
import 'package:prism_ui/icons/icons.dart';
import 'package:prism_ui/prism_ui.dart';

/// Liquid Glass container backed directly by FlClash's prism_ui [LiquidGlass]
/// GLSL shader when enabled, cleanly falling back to an elevated superellipse
/// [Surface] when Liquid Glass is turned off in Appearance settings.
class PrismGlassPanel extends StatelessWidget {
  final Widget child;
  final double cornerRadius;
  final EdgeInsetsGeometry? padding;
  final EdgeInsetsGeometry? margin;
  final Color? tintColor;
  final bool pill;
  final bool darkTint;

  const PrismGlassPanel({
    super.key,
    required this.child,
    this.cornerRadius = AppCorner.xl,
    this.padding,
    this.margin,
    this.tintColor,
    this.pill = false,
    this.darkTint = false,
  });

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;
    final glassEnabled = LiquidGlassScope.of(context);
    final isDark = cs.brightness == Brightness.dark;

    final borderRadius = pill ? null : AppRadius.all(cornerRadius);
    final content = padding != null
        ? Padding(padding: padding!, child: child)
        : child;

    Widget pane;
    if (glassEnabled) {
      final style = tintColor != null
          ? LiquidGlassStyle.tinted(cs, tintColor!)
          : (darkTint
              ? LiquidGlassStyle.tinted(cs, const Color(0xCC0F172A))
              : (pill
                  ? LiquidGlassStyle.pill(cs)
                  : LiquidGlassStyle.regular(cs)));
      pane = LiquidGlass(
        style: style,
        borderRadius: borderRadius,
        shadows: [
          BoxShadow(
            color: const Color(0xFF000000).withValues(alpha: isDark ? 0.34 : 0.12),
            blurRadius: 18,
            offset: const Offset(0, 6),
          ),
        ],
        child: content,
      );
    } else {
      final bg = darkTint
          ? const Color(0xEA0F172A)
          : (tintColor ?? SurfaceLevel.floatingOf(cs).colorOf(cs).withValues(alpha: 0.94));
      pane = DecoratedBox(
        decoration: ShapeDecoration(
          color: bg,
          shape: RoundedSuperellipseBorder(
            borderRadius: pill ? AppRadius.full : AppRadius.all(cornerRadius),
            side: BorderSide(
              color: cs.outlineVariant.withValues(alpha: isDark ? 0.45 : 0.6),
              width: 0.8,
            ),
          ),
          shadows: [
            BoxShadow(
              color: const Color(0xFF000000).withValues(alpha: isDark ? 0.30 : 0.10),
              blurRadius: 14,
              offset: const Offset(0, 4),
            ),
          ],
        ),
        child: content,
      );
    }

    if (margin != null) {
      pane = Padding(padding: margin!, child: pane);
    }
    return RepaintBoundary(child: pane);
  }
}

/// Floating circular liquid-glass map action button using prism_ui PressRegion + LiquidGlass.
class PrismGlassCircleButton extends StatefulWidget {
  final Glyph glyph;
  final String tooltip;
  final bool active;
  final VoidCallback onTap;

  const PrismGlassCircleButton({
    super.key,
    required this.glyph,
    required this.tooltip,
    required this.active,
    required this.onTap,
  });

  @override
  State<PrismGlassCircleButton> createState() => _PrismGlassCircleButtonState();
}

class _PrismGlassCircleButtonState extends State<PrismGlassCircleButton> {
  bool _pressed = false;

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;
    final glassEnabled = LiquidGlassScope.of(context);
    final isDark = cs.brightness == Brightness.dark;

    final iconWidget = SizedBox.square(
      dimension: 46,
      child: Center(
        child: GlyphIcon(
          widget.glyph,
          size: 21,
          fill: widget.active ? 1 : 0,
          color: widget.active ? cs.onPrimary : cs.onSurface,
        ),
      ),
    );

    final Widget surface = glassEnabled
        ? LiquidGlass(
            style: widget.active
                ? LiquidGlassStyle.tinted(cs, cs.primary)
                : LiquidGlassStyle.pill(cs),
            pressed: _pressed,
            shadows: [
              BoxShadow(
                color: const Color(0xFF000000)
                    .withValues(alpha: isDark ? 0.32 : 0.12),
                blurRadius: 14,
                offset: const Offset(0, 4),
              ),
            ],
            child: iconWidget,
          )
        : DecoratedBox(
            decoration: ShapeDecoration(
              color: widget.active
                  ? cs.primary
                  : SurfaceLevel.floatingOf(cs).colorOf(cs).withValues(alpha: 0.94),
              shape: AppShape.circle,
              shadows: [
                BoxShadow(
                  color: const Color(0xFF000000)
                      .withValues(alpha: isDark ? 0.28 : 0.10),
                  blurRadius: 12,
                  offset: const Offset(0, 4),
                ),
              ],
            ),
            child: iconWidget,
          );

    return Tooltip(
      message: widget.tooltip,
      child: Semantics(
        button: true,
        label: widget.tooltip,
        child: GestureDetector(
          onTapDown: (_) => setState(() => _pressed = true),
          onTapUp: (_) => setState(() => _pressed = false),
          onTapCancel: () => setState(() => _pressed = false),
          onTap: widget.onTap,
          child: AnimatedScale(
            scale: _pressed ? 0.92 : 1.0,
            duration: const Duration(milliseconds: 120),
            child: surface,
          ),
        ),
      ),
    );
  }
}

/// Compact pill badge styled with prism_ui superellipse corners.
class PrismBadge extends StatelessWidget {
  final String text;
  final Color color;
  final Color? foregroundColor;

  const PrismBadge({
    super.key,
    required this.text,
    required this.color,
    this.foregroundColor,
  });

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: ShapeDecoration(
        color: color.withValues(alpha: 0.14),
        shape: AppShape.sm,
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
        child: Text(
          text,
          style: AppTextStyle.caption2
              .of(context, emphasized: true)
              .copyWith(color: foregroundColor ?? color),
        ),
      ),
    );
  }
}

/// Lightweight pressable pill chip with optional glyph and tonal/selected styling.
class PrismPillButton extends StatelessWidget {
  final Glyph? glyph;
  final String label;
  final bool selected;
  final bool tonal;
  final bool enabled;
  final VoidCallback? onTap;

  const PrismPillButton({
    super.key,
    this.glyph,
    required this.label,
    this.selected = false,
    this.tonal = false,
    this.enabled = true,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;
    final active = enabled && onTap != null;
    final bg = !active
        ? cs.surfaceContainerHighest.withValues(alpha: 0.45)
        : (selected
            ? cs.primary
            : (tonal
                ? cs.primaryContainer.withValues(alpha: 0.72)
                : cs.surfaceContainerHighest.withValues(alpha: 0.72)));
    final fg = !active
        ? cs.onSurface.withValues(alpha: 0.35)
        : (selected
            ? cs.onPrimary
            : (tonal ? cs.onPrimaryContainer : cs.onSurface));

    return PressRegion(
      onTap: active ? onTap : null,
      child: DecoratedBox(
        decoration: ShapeDecoration(
          color: bg,
          shape: AppShape.full,
        ),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 7),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              if (glyph != null) ...[
                GlyphIcon(glyph!, size: 15, fill: selected ? 1 : 0, color: fg),
                const SizedBox(width: 5),
              ],
              Text(
                label,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: AppTextStyle.caption1
                    .of(context, emphasized: selected || tonal)
                    .copyWith(color: fg),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
