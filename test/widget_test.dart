import 'package:flutter/widgets.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:prism_ui/prism_ui.dart';
import 'package:stride/models/stride_models.dart';
import 'package:stride/ui/onboarding_page.dart';
import 'package:stride/ui/routes_page.dart';
import 'package:stride/ui/settings_page.dart';
import 'package:stride/ui/stride_glyphs.dart';
import 'package:stride/ui/stride_l10n.dart';

void main() {
  test('formatDistance formats meters and kilometers cleanly', () {
    expect(formatDistance(418), '418 m');
    expect(formatDistance(3250), '3.25 km');
  });

  test('formatPace computes min/km accurately', () {
    expect(formatPace(0.0), '--');
    expect(formatPace(3.333333), "5'00\"/km");
  });

  test('SimConfig serializes and deserializes round-trip', () {
    const cfg = SimConfig(
      runMode: RunModeType.root,
      minSpeedMps: 2.2,
      maxSpeedMps: 3.6,
      driftEnabled: true,
      maxDriftMeters: 4.5,
      cadenceEnabled: true,
      minCadenceSpm: 165,
      maxCadenceSpm: 185,
      loopMode: LoopModeType.pingPong,
    );
    final decoded = SimConfig.fromMap(cfg.toMap());
    expect(decoded.runMode, RunModeType.root);
    expect(decoded.minSpeedMps, 2.2);
    expect(decoded.maxSpeedMps, 3.6);
    expect(decoded.maxDriftMeters, 4.5);
    expect(decoded.cadenceEnabled, true);
    expect(decoded.loopMode, LoopModeType.pingPong);
  });

  test('smoothRouteCorners preserves endpoints and adds smooth intermediate curve points', () {
    const raw = [
      GeoPoint(27.9170, 112.9204),
      GeoPoint(27.9180, 112.9204),
      GeoPoint(27.9180, 112.9214),
    ];
    final smoothed = smoothRouteCorners(raw, iterations: 2);
    expect(smoothed.length, greaterThan(raw.length));
    expect(smoothed.first.lat, raw.first.lat);
    expect(smoothed.first.lng, raw.first.lng);
    expect(smoothed.last.lat, raw.last.lat);
    expect(smoothed.last.lng, raw.last.lng);
    expect(computePolylineDistance(smoothed), greaterThan(100));
  });

  Widget wrapPrism(Widget home) => PrismApp(
        liquidGlass: null,
        theme: ThemeData(
          colorScheme: ColorScheme.fromSeed(
            seedColor: const Color(0xFF007AFF),
            style: ColorStyle.vivid,
          ),
        ),
        localizationsDelegates: [StrideUiLocalizations.delegate],
        builder: (context, child) {
          final size = MediaQuery.sizeOf(context);
          return ViewScope(
            size: size,
            isMobile: size.width < 600,
            child: child!,
          );
        },
        home: home,
      );

  testWidgets('PrismApp renders RoutesPage cleanly', (WidgetTester tester) async {
    tester.view.physicalSize = const Size(412, 915);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      wrapPrism(
        RoutesPage(
          routes: const [],
          places: const [],
          onRefresh: () {},
          onReplayRoute: (_) {},
          onSelectPlace: (_) {},
          onCreateRouteOnMap: () {},
          onPickPlaceOnMap: () {},
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('路线与地点库'), findsOneWidget);
    expect(find.text('暂无已保存的路线'), findsOneWidget);
  });

  testWidgets('PrismApp renders OnboardingPage and NavigationDock cleanly', (
    WidgetTester tester,
  ) async {
    tester.view.physicalSize = const Size(412, 915);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    await tester.pumpWidget(
      wrapPrism(OnboardingPage(onFinished: () {})),
    );
    await tester.pump();
    expect(find.text('欢迎使用 Stride'), findsOneWidget);
    expect(find.text('进入 Stride'), findsOneWidget);

    await tester.pumpWidget(
      wrapPrism(
        const Align(
          alignment: Alignment.bottomCenter,
          child: NavigationDock(
            destinations: [
              NavigationDockDestination(glyph: StrideGlyphs.map, label: '地图'),
              NavigationDockDestination(glyph: StrideGlyphs.route, label: '路线库'),
              NavigationDockDestination(glyph: StrideGlyphs.settings, label: '设置'),
            ],
            selectedIndex: 0,
            onSelected: _noopInt,
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
    expect(find.text('地图'), findsOneWidget);
    expect(find.text('路线库'), findsOneWidget);
    expect(find.text('设置'), findsOneWidget);
  });

  testWidgets('PrismApp renders SettingsPage cleanly', (
    WidgetTester tester,
  ) async {
    tester.view.physicalSize = const Size(412, 915);
    tester.view.devicePixelRatio = 1.0;
    addTearDown(tester.view.reset);

    final updateProgress = ValueNotifier<UpdateProgress>(const UpdateProgress());
    final moduleProgress = ValueNotifier<ModuleDownloadProgress>(
      const ModuleDownloadProgress(),
    );
    addTearDown(updateProgress.dispose);
    addTearDown(moduleProgress.dispose);

    await tester.pumpWidget(
      wrapPrism(
        SettingsPage(
          config: const SimConfig(),
          snapshot: const SimSnapshot(),
          rootStatus: const RootStatus(),
          batteryWhitelisted: false,
          updateProgress: updateProgress,
          moduleProgress: moduleProgress,
          themeMode: ThemeMode.system,
          seedColor: const Color(0xFF007AFF),
          colorStyle: ColorStyle.vivid,
          liquidGlass: LiquidGlassQuality.ultra,
          onConfigChanged: (_) {},
          onRefreshRoot: () async => const RootStatus(),
          onRefreshBattery: () {},
          onThemeModeChanged: (_) {},
          onSeedColorChanged: (_) {},
          onColorStyleChanged: (_) {},
          onLiquidGlassChanged: (_) {},
        ),
      ),
    );
    await tester.pump();
    expect(find.text('设置与环境'), findsOneWidget);
    expect(find.text('外观与 Prism UI 液态玻璃'), findsOneWidget);
  });
}

void _noopInt(int _) {}
