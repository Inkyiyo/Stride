import 'dart:ui';
import 'package:flutter/material.dart';

/// Performance-optimized frosted-glass surface (RepaintBoundary + tuned BackdropFilter sigma)
/// so live 60fps Baidu TextureMapView stays silky smooth while keeping authentic glassmorphism.
class GlassSurface extends StatelessWidget {
  final Widget child;
  final double borderRadius;
  final double blurSigma;
  final bool enableBlur;
  final EdgeInsetsGeometry? padding;
  final EdgeInsetsGeometry? margin;
  final Color? tintColor;
  final double opacity;

  const GlassSurface({
    super.key,
    required this.child,
    this.borderRadius = 22,
    this.blurSigma = 11,
    this.enableBlur = true,
    this.padding,
    this.margin,
    this.tintColor,
    this.opacity = 0.78,
  });

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final baseColor = tintColor ?? (isDark ? const Color(0xFF0F172A) : Colors.white);
    final borderColor = isDark
        ? Colors.white.withValues(alpha: 0.14)
        : Colors.white.withValues(alpha: 0.80);

    final inner = Container(
      padding: padding,
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(borderRadius),
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [
            baseColor.withValues(alpha: (opacity + 0.08).clamp(0.0, 0.96)),
            baseColor.withValues(alpha: (opacity - 0.04).clamp(0.0, 0.96)),
          ],
        ),
        border: Border.all(color: borderColor, width: 1.0),
      ),
      child: child,
    );

    return RepaintBoundary(
      child: Container(
        margin: margin,
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(borderRadius),
          boxShadow: [
            BoxShadow(
              color: Colors.black.withValues(alpha: isDark ? 0.30 : 0.10),
              blurRadius: 14,
              offset: const Offset(0, 4),
            ),
          ],
        ),
        child: ClipRRect(
          borderRadius: BorderRadius.circular(borderRadius),
          child: enableBlur
              ? BackdropFilter(
                  filter: ImageFilter.blur(sigmaX: blurSigma, sigmaY: blurSigma),
                  child: inner,
                )
              : inner,
        ),
      ),
    );
  }
}

class GlassCircleButton extends StatelessWidget {
  final IconData icon;
  final String tooltip;
  final bool active;
  final VoidCallback onTap;

  const GlassCircleButton({
    super.key,
    required this.icon,
    required this.tooltip,
    required this.active,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    // Small floating buttons use lightweight translucent glass without extra full-screen blur pass
    return GlassSurface(
      borderRadius: 24,
      enableBlur: false,
      tintColor: active ? cs.primary : null,
      opacity: active ? 0.92 : 0.86,
      child: InkWell(
        borderRadius: BorderRadius.circular(24),
        onTap: onTap,
        child: Tooltip(
          message: tooltip,
          child: SizedBox(
            width: 46,
            height: 46,
            child: Icon(
              icon,
              size: 21,
              color: active ? cs.onPrimary : cs.onSurface,
            ),
          ),
        ),
      ),
    );
  }
}
