import 'package:flutter/widgets.dart';
import 'package:prism_ui/icons/icons.dart';
import 'package:prism_ui/prism_ui.dart';

export 'package:prism_ui/icons/icons.dart';

/// Stroke-based 24x24 glyphs built on prism_ui's Glyph engine,
/// giving Stride native FlClash-style icons across NavigationDock and chrome.
abstract final class StrideGlyphs {
  static const map = Glyph([
    GlyphPolyline([
      GlyphVertex(3, 6.5, 1.0),
      GlyphVertex(9, 4.2, 1.0),
      GlyphVertex(15, 6.5, 1.0),
      GlyphVertex(21, 4.2, 1.0),
      GlyphVertex(21, 17.5, 1.0),
      GlyphVertex(15, 19.8, 1.0),
      GlyphVertex(9, 17.5, 1.0),
      GlyphVertex(3, 19.8, 1.0),
    ], closed: true),
    GlyphPolyline([
      GlyphVertex(9, 4.8),
      GlyphVertex(9, 17.0),
    ], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(15, 7.0),
      GlyphVertex(15, 19.2),
    ], role: GlyphRole.line),
  ]);

  static const route = Glyph([
    GlyphCircle(6, 18, 2.5),
    GlyphCircle(18, 6, 2.5),
    GlyphPath(
      'M8.5 18 H14.5 C17 18 17 12.5 14 12.5 H10 C7 12.5 7 6 9.5 6 H15.5',
      role: GlyphRole.line,
    ),
  ]);

  static const settings = Glyph([
    GlyphPolyline([
      GlyphVertex(4, 7),
      GlyphVertex(20, 7),
    ], role: GlyphRole.line),
    GlyphCircle(9, 7, 2.4),
    GlyphPolyline([
      GlyphVertex(4, 17),
      GlyphVertex(20, 17),
    ], role: GlyphRole.line),
    GlyphCircle(15, 17, 2.4),
  ]);

  static const locate = Glyph([
    GlyphCircle(12, 12, 5.2),
    GlyphCircle(12, 12, 1.6, solid: true, role: GlyphRole.detail),
    GlyphPolyline([GlyphVertex(12, 3), GlyphVertex(12, 5.8)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(12, 18.2), GlyphVertex(12, 21)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(3, 12), GlyphVertex(5.8, 12)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(18.2, 12), GlyphVertex(21, 12)], role: GlyphRole.line),
  ]);

  static const layers = Glyph([
    GlyphPolyline([
      GlyphVertex(12, 4.5, 0.8),
      GlyphVertex(20.5, 9.2, 0.8),
      GlyphVertex(12, 13.8, 0.8),
      GlyphVertex(3.5, 9.2, 0.8),
    ], closed: true),
    GlyphPolyline([
      GlyphVertex(4.2, 13.6),
      GlyphVertex(12, 17.8, 0.8),
      GlyphVertex(19.8, 13.6),
    ], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(4.2, 17.2),
      GlyphVertex(12, 21.0, 0.8),
      GlyphVertex(19.8, 17.2),
    ], role: GlyphRole.line),
  ]);

  static const joystick = Glyph([
    GlyphBox(3.5, 7, 20.5, 17, 5),
    GlyphPolyline([GlyphVertex(8.5, 10), GlyphVertex(8.5, 14)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(6.5, 12), GlyphVertex(10.5, 12)], role: GlyphRole.line),
    GlyphCircle(15.2, 11.1, 1.0, solid: true, role: GlyphRole.detail),
    GlyphCircle(17.5, 13.1, 1.0, solid: true, role: GlyphRole.detail),
  ]);

  static const play = Glyph([
    GlyphPolyline([
      GlyphVertex(7.2, 5.2, 1.2),
      GlyphVertex(19.0, 12.0, 1.2),
      GlyphVertex(7.2, 18.8, 1.2),
    ], closed: true),
  ]);

  static const stop = Glyph([
    GlyphBox(6, 6, 18, 18, 3.2),
  ]);

  static const add = Glyph([
    GlyphPolyline([GlyphVertex(12, 5), GlyphVertex(12, 19)], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(5, 12), GlyphVertex(19, 12)], role: GlyphRole.line),
  ]);

  static const upload = Glyph([
    GlyphPolyline([GlyphVertex(12, 15.5), GlyphVertex(12, 5)], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(7.5, 9.5),
      GlyphVertex(12, 5, 0.5),
      GlyphVertex(16.5, 9.5),
    ], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(5, 16.5),
      GlyphVertex(5, 19, 1.2),
      GlyphVertex(19, 19, 1.2),
      GlyphVertex(19, 16.5),
    ], role: GlyphRole.line),
  ]);

  static const download = Glyph([
    GlyphPolyline([GlyphVertex(12, 5), GlyphVertex(12, 15.5)], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(7.5, 11),
      GlyphVertex(12, 15.5, 0.5),
      GlyphVertex(16.5, 11),
    ], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(5, 16.5),
      GlyphVertex(5, 19, 1.2),
      GlyphVertex(19, 19, 1.2),
      GlyphVertex(19, 16.5),
    ], role: GlyphRole.line),
  ]);

  static const bookmark = Glyph([
    GlyphPolyline([
      GlyphVertex(6.5, 4.5, 1.5),
      GlyphVertex(17.5, 4.5, 1.5),
      GlyphVertex(17.5, 19.5, 0.8),
      GlyphVertex(12, 15.6, 0.6),
      GlyphVertex(6.5, 19.5, 0.8),
    ], closed: true),
  ]);

  static const trash = Glyph([
    GlyphPolyline([GlyphVertex(4.5, 7), GlyphVertex(19.5, 7)], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(9.2, 7),
      GlyphVertex(9.8, 4.5, 0.8),
      GlyphVertex(14.2, 4.5, 0.8),
      GlyphVertex(14.8, 7),
    ], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(6.5, 7),
      GlyphVertex(7.5, 19.5, 1.5),
      GlyphVertex(16.5, 19.5, 1.5),
      GlyphVertex(17.5, 7),
    ], role: GlyphRole.line),
  ]);

  static const undo = Glyph([
    GlyphPolyline([
      GlyphVertex(8.5, 5.5),
      GlyphVertex(4.5, 9.5, 0.5),
      GlyphVertex(8.5, 13.5),
    ], role: GlyphRole.line),
    GlyphPath('M5 9.5 H14.5 C17.8 9.5 20 11.7 20 14.8 C20 17.8 17.8 19.5 14.5 19.5 H10', role: GlyphRole.line),
  ]);

  static const refresh = Glyph([
    GlyphPath('M19 12 A7 7 0 1 1 17 7.1', role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(17.2, 4.2),
      GlyphVertex(17.6, 7.6, 0.3),
      GlyphVertex(14.2, 7.8),
    ], role: GlyphRole.line),
  ]);

  static const shield = Glyph([
    GlyphPath('M12 3.5 L19 6.5 V12 C19 16.4 15.8 19.5 12 20.8 C8.2 19.5 5 16.4 5 12 V6.5 Z'),
  ]);

  static const bolt = Glyph([
    GlyphPolyline([
      GlyphVertex(13.2, 3.8, 0.6),
      GlyphVertex(6.2, 13.2, 0.6),
      GlyphVertex(11.6, 13.2, 0.4),
      GlyphVertex(10.8, 20.2, 0.6),
      GlyphVertex(17.8, 10.8, 0.6),
      GlyphVertex(12.4, 10.8, 0.4),
    ], closed: true),
  ]);

  static const externalLink = Glyph([
    GlyphPolyline([
      GlyphVertex(14, 5),
      GlyphVertex(19, 5, 0.5),
      GlyphVertex(19, 10),
    ], role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(11, 13), GlyphVertex(18.8, 5.2)], role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(11, 6),
      GlyphVertex(6, 6, 1.5),
      GlyphVertex(6, 18, 1.5),
      GlyphVertex(18, 18, 1.5),
      GlyphVertex(18, 13),
    ], role: GlyphRole.line),
  ]);

  static const compass = Glyph([
    GlyphCircle(12, 12, 8.5),
    GlyphPolyline([
      GlyphVertex(15.6, 8.4, 0.5),
      GlyphVertex(13.4, 13.4, 0.5),
      GlyphVertex(8.4, 15.6, 0.5),
      GlyphVertex(10.6, 10.6, 0.5),
    ], closed: true, role: GlyphRole.detail),
  ]);

  static const speed = Glyph([
    GlyphPath('M4.5 16.5 A8 8 0 1 1 19.5 16.5', role: GlyphRole.line),
    GlyphPolyline([GlyphVertex(12, 14), GlyphVertex(16.2, 9.8)], role: GlyphRole.line),
    GlyphCircle(12, 14, 1.4, solid: true, role: GlyphRole.detail),
  ]);

  static const wave = Glyph([
    GlyphPath('M3.5 12 C6 8 9 8 12 12 C15 16 18 16 20.5 12', role: GlyphRole.line),
  ]);

  static const repeat = Glyph([
    GlyphPolyline([
      GlyphVertex(16, 4.5),
      GlyphVertex(19, 7.2, 0.4),
      GlyphVertex(16, 10),
    ], role: GlyphRole.line),
    GlyphPath('M5 11.5 V9.5 C5 8 6.2 7.2 7.8 7.2 H18.5', role: GlyphRole.line),
    GlyphPolyline([
      GlyphVertex(8, 19.5),
      GlyphVertex(5, 16.8, 0.4),
      GlyphVertex(8, 14),
    ], role: GlyphRole.line),
    GlyphPath('M19 12.5 V14.5 C19 16 17.8 16.8 16.2 16.8 H5.5', role: GlyphRole.line),
  ]);

  static const run = Glyph([
    GlyphCircle(14.5, 5.5, 1.8),
    GlyphPath('M8 10.2 L11.5 8.5 L15 10.5 L18 9.2', role: GlyphRole.line),
    GlyphPath('M12.2 10 L10.2 14.2 L6.5 17.5', role: GlyphRole.line),
    GlyphPath('M10.5 14 L14.5 15.2 L16.2 19.5', role: GlyphRole.line),
  ]);
}

/// Shows an iOS-style floating Prism UI notification banner at the top of the app.
void showStrideBanner(
  BuildContext context,
  String message, {
  BannerLevel level = BannerLevel.info,
  VoidCallback? onTap,
}) {
  BannerHost.maybeOf(context)?.show(message, level: level, onTap: onTap);
}
