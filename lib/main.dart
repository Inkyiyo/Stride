import 'dart:async';
import 'package:flutter/widgets.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:prism_ui/prism_ui.dart';
import 'models/stride_models.dart';
import 'services/stride_bridge.dart';
import 'ui/map_page.dart';
import 'ui/onboarding_page.dart';
import 'ui/routes_page.dart';
import 'ui/settings_page.dart';
import 'ui/stride_glyphs.dart';
import 'ui/stride_l10n.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const StrideApp());
}

class StrideApp extends StatefulWidget {
  const StrideApp({super.key});

  @override
  State<StrideApp> createState() => _StrideAppState();
}

class _StrideAppState extends State<StrideApp> {
  ThemeMode _themeMode = ThemeMode.system;
  Color _seedColor = const Color(0xFF007AFF);
  ColorStyle _colorStyle = ColorStyle.vivid;
  LiquidGlassQuality? _liquidGlass = LiquidGlassQuality.ultra;
  bool? _onboardingDone;

  @override
  void initState() {
    super.initState();
    StrideBridge.isOnboardingDone().then((done) {
      if (mounted) setState(() => _onboardingDone = done);
    });
  }

  @override
  Widget build(BuildContext context) {
    return PrismApp(
      title: 'Stride',
      debugShowCheckedModeBanner: false,
      themeMode: _themeMode,
      liquidGlass: _liquidGlass,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(
          seedColor: _seedColor,
          brightness: Brightness.light,
          style: _colorStyle,
        ),
      ),
      darkTheme: ThemeData(
        colorScheme: ColorScheme.fromSeed(
          seedColor: _seedColor,
          brightness: Brightness.dark,
          style: _colorStyle,
        ),
      ),
      supportedLocales: const [Locale('zh', 'CN'), Locale('en', 'US')],
      localizationsDelegates: const [
        StrideUiLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
      ],
      builder: (context, child) {
        final size = MediaQuery.sizeOf(context);
        return ViewScope(
          size: size,
          isMobile: size.width < 600,
          child: child!,
        );
      },
      home: _onboardingDone == null
          ? Builder(
              builder: (ctx) => Surface(
                color: SurfaceLevel.page.colorOf(ctx.colorScheme),
                child: const Center(child: ActivityIndicator.page()),
              ),
            )
          : (_onboardingDone == false
              ? OnboardingPage(
                  onFinished: () => setState(() => _onboardingDone = true),
                )
              : StrideHomeShell(
                  themeMode: _themeMode,
                  seedColor: _seedColor,
                  colorStyle: _colorStyle,
                  liquidGlass: _liquidGlass,
                  onThemeModeChanged: (m) => setState(() => _themeMode = m),
                  onSeedColorChanged: (c) => setState(() => _seedColor = c),
                  onColorStyleChanged: (s) => setState(() => _colorStyle = s),
                  onLiquidGlassChanged: (q) => setState(() => _liquidGlass = q),
                )),
    );
  }
}

class StrideHomeShell extends StatefulWidget {
  final ThemeMode themeMode;
  final Color seedColor;
  final ColorStyle colorStyle;
  final LiquidGlassQuality? liquidGlass;
  final ValueChanged<ThemeMode> onThemeModeChanged;
  final ValueChanged<Color> onSeedColorChanged;
  final ValueChanged<ColorStyle> onColorStyleChanged;
  final ValueChanged<LiquidGlassQuality?> onLiquidGlassChanged;

  const StrideHomeShell({
    super.key,
    required this.themeMode,
    required this.seedColor,
    required this.colorStyle,
    required this.liquidGlass,
    required this.onThemeModeChanged,
    required this.onSeedColorChanged,
    required this.onColorStyleChanged,
    required this.onLiquidGlassChanged,
  });

  @override
  State<StrideHomeShell> createState() => _StrideHomeShellState();
}

class _StrideHomeShellState extends State<StrideHomeShell> {
  int _tabIndex = 0;
  SimMode _mode = SimMode.singlePoint;
  SimConfig _config = const SimConfig();
  SimSnapshot _snapshot = const SimSnapshot();
  RootStatus _rootStatus = const RootStatus();
  bool _batteryWhitelisted = false;
  final ValueNotifier<UpdateProgress> _updateProgress =
      ValueNotifier<UpdateProgress>(const UpdateProgress());
  final ValueNotifier<ModuleDownloadProgress> _moduleProgress =
      ValueNotifier<ModuleDownloadProgress>(const ModuleDownloadProgress());

  GeoPoint _singlePoint = const GeoPoint(39.90923, 116.397428);
  GeoPoint _singleWgsPoint = const GeoPoint(39.9030, 116.3845);
  String _singleAddress = '正在定位...';
  int? _activePlaceId;

  List<GeoPoint> _rawRoutePoints = [];
  bool _smoothCorners = true;
  String _routeName = '自定义路线';
  double _routeDistanceMeters = 0.0;
  int? _activeRouteId;

  List<SavedRouteItem> _savedRoutes = [];
  List<SavedPlaceItem> _savedPlaces = [];

  List<GeoPoint> get _effectiveRoutePoints =>
      _smoothCorners ? smoothRouteCorners(_rawRoutePoints) : _rawRoutePoints;

  StreamSubscription<Map<dynamic, dynamic>>? _eventSub;
  String _lastShownError = '';

  static const _destinations = [
    NavigationDockDestination(glyph: StrideGlyphs.map, label: '地图'),
    NavigationDockDestination(glyph: StrideGlyphs.route, label: '路线库'),
    NavigationDockDestination(glyph: StrideGlyphs.settings, label: '设置'),
  ];

  @override
  void initState() {
    super.initState();
    _bootstrap();
  }

  @override
  void dispose() {
    _eventSub?.cancel();
    _updateProgress.dispose();
    _moduleProgress.dispose();
    super.dispose();
  }

  Future<void> _bootstrap() async {
    _eventSub = StrideBridge.events.listen(_handleNativeEvent);
    final lastLoc = await StrideBridge.getLastLocation();
    if (lastLoc != null && mounted) {
      final lat = (lastLoc['lat'] as num).toDouble();
      final lng = (lastLoc['lng'] as num).toDouble();
      final addr = lastLoc['address']?.toString() ?? '上次位置';
      final wgs = await StrideBridge.bd09ToWgs84(lat, lng);
      if (mounted) {
        setState(() {
          _singlePoint = GeoPoint(lat, lng);
          _singleWgsPoint = wgs;
          _singleAddress = addr;
        });
      }
    }
    await StrideBridge.requestPermissions();
    final cfg = await StrideBridge.loadConfig();
    final root = await StrideBridge.checkRootStatus();
    final battery = await StrideBridge.isIgnoringBatteryOptimizations();
    final routes = await StrideBridge.listRoutes();
    final places = await StrideBridge.listPlaces();
    if (!mounted) return;
    setState(() {
      _config = cfg;
      _rootStatus = root;
      _batteryWhitelisted = battery;
      _savedRoutes = routes;
      _savedPlaces = places;
    });

    _locateMe();
  }

  void _handleNativeEvent(Map<dynamic, dynamic> event) {
    final type = event['type']?.toString();
    if (type == 'snapshot') {
      final snap = SimSnapshot.fromMap(event);
      if (!mounted) return;
      setState(() => _snapshot = snap);
      if (snap.errorMessage.isNotEmpty && snap.errorMessage != _lastShownError) {
        _lastShownError = snap.errorMessage;
        _showMockPermissionDialog(snap.errorMessage);
      } else if (!snap.isRunning) {
        _lastShownError = '';
      }
    } else if (type == 'map_tap') {
      final lat = (event['lat'] as num).toDouble();
      final lng = (event['lng'] as num).toDouble();
      final poi = event['poiName']?.toString();
      _onPointPicked(GeoPoint(lat, lng), poi?.isNotEmpty == true ? poi : null);
    } else if (type == 'permissions_granted') {
      _locateMe();
    } else if (type == 'update_progress') {
      final done = (event['downloadedBytes'] as num?)?.toInt() ?? 0;
      final total = (event['totalBytes'] as num?)?.toInt() ?? 0;
      final pct = (event['percent'] as num?)?.toInt() ?? 0;
      _updateProgress.value = _updateProgress.value.copyWith(
        isDownloading: pct < 100,
        downloadedBytes: done,
        totalBytes: total > 0 ? total : _updateProgress.value.totalBytes,
        percent: pct,
      );
    } else if (type == 'module_download_progress') {
      final id = event['id']?.toString() ?? _moduleProgress.value.id;
      final fileName =
          event['fileName']?.toString() ?? _moduleProgress.value.fileName;
      final done = (event['downloadedBytes'] as num?)?.toInt() ?? 0;
      final total = (event['totalBytes'] as num?)?.toInt() ?? 0;
      final pct = (event['percent'] as num?)?.toInt() ?? 0;
      _moduleProgress.value = _moduleProgress.value.copyWith(
        isDownloading: pct < 100,
        id: id,
        fileName: fileName,
        downloadedBytes: done,
        totalBytes: total > 0 ? total : _moduleProgress.value.totalBytes,
        percent: pct,
      );
    }
  }

  void _showMockPermissionDialog(String msg) {
    showFloatingDialog<void>(
      context: context,
      child: AlertDialog(
        title: '需要模拟位置权限',
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(),
            child: const Text('取消'),
          ),
          TextButton(
            onPressed: () {
              Navigator.of(context).pop();
              StrideBridge.openDeveloperOptions();
            },
            child: const Text('打开开发者选项'),
          ),
        ],
        child: Text(msg, style: AppTextStyle.subheadline.of(context)),
      ),
    );
  }

  Future<void> _onPointPicked(GeoPoint pt, String? label) async {
    if (_mode == SimMode.singlePoint) {
      final wgs = await StrideBridge.bd09ToWgs84(pt.lat, pt.lng);
      if (!mounted) return;
      setState(() {
        _singlePoint = pt;
        _singleWgsPoint = wgs;
        _activePlaceId = null;
        if (label != null) _singleAddress = label;
      });
      await _syncOverlays();
      if (_snapshot.isRunning && _snapshot.mode == SimMode.singlePoint) {
        await StrideBridge.updateSinglePoint(pt);
      }
      if (label == null) {
        final geo = await StrideBridge.reverseGeocode(pt.lat, pt.lng);
        if (!mounted) return;
        setState(() => _singleAddress = geo['address'] ?? '已选位置');
      }
    } else {
      setState(() {
        _rawRoutePoints = [..._rawRoutePoints, pt];
        _activeRouteId = null;
        _routeDistanceMeters = computePolylineDistance(_effectiveRoutePoints);
      });
      await _syncOverlays();
    }
  }

  Future<void> _onSelectSearchPoint(GeoPoint pt, String? label) async {
    await StrideBridge.moveCamera(pt.lat, pt.lng, zoom: 16.5);
    await _onPointPicked(pt, label);
  }

  Future<void> _locateMe() async {
    final loc = await StrideBridge.locateMe();
    if (loc == null || !mounted) return;
    final lat = (loc['lat'] as num).toDouble();
    final lng = (loc['lng'] as num).toDouble();
    final addr = loc['address']?.toString() ?? '当前位置';
    if (!_snapshot.isRunning && _mode == SimMode.singlePoint) {
      final wgs = await StrideBridge.bd09ToWgs84(lat, lng);
      if (!mounted) return;
      setState(() {
        _singlePoint = GeoPoint(lat, lng);
        _singleWgsPoint = wgs;
        _singleAddress = addr;
      });
      await _syncOverlays();
    }
  }

  Future<void> _syncOverlays() async {
    await StrideBridge.syncMapOverlays(
      mode: _mode,
      singlePoint: _singlePoint,
      routePoints: _effectiveRoutePoints,
    );
  }

  Future<void> _onModeChanged(SimMode mode) async {
    setState(() => _mode = mode);
    await _syncOverlays();
  }

  Future<void> _onConfigChanged(SimConfig cfg) async {
    setState(() => _config = cfg);
    await StrideBridge.saveConfig(cfg);
  }

  Future<void> _onUndoPoint() async {
    if (_rawRoutePoints.isEmpty) return;
    setState(() {
      _rawRoutePoints = _rawRoutePoints.sublist(0, _rawRoutePoints.length - 1);
      _activeRouteId = null;
      _routeDistanceMeters = computePolylineDistance(_effectiveRoutePoints);
    });
    await _syncOverlays();
  }

  Future<void> _onClearRoute() async {
    setState(() {
      _rawRoutePoints = [];
      _activeRouteId = null;
      _routeName = '自定义路线';
      _routeDistanceMeters = 0.0;
    });
    await _syncOverlays();
  }

  Future<void> _onToggleSmoothCorners(bool enabled) async {
    setState(() {
      _smoothCorners = enabled;
      _routeDistanceMeters = computePolylineDistance(_effectiveRoutePoints);
    });
    await _syncOverlays();
  }

  Future<void> _onSaveRoute(String name) async {
    final id = await StrideBridge.saveRoute(name, _effectiveRoutePoints, _config);
    final routes = await StrideBridge.listRoutes();
    if (!mounted) return;
    setState(() {
      _routeName = name;
      _activeRouteId = id > 0 ? id : null;
      _savedRoutes = routes;
    });
    showStrideBanner(context, '已保存路线：$name', level: BannerLevel.success);
  }

  Future<void> _onSaveCurrentPlace(String name) async {
    final id = await StrideBridge.savePlace(
      name: name,
      address: _singleAddress,
      lat: _singlePoint.lat,
      lng: _singlePoint.lng,
    );
    final places = await StrideBridge.listPlaces();
    if (!mounted) return;
    setState(() {
      _activePlaceId = id > 0 ? id : null;
      _singleAddress = name;
      _savedPlaces = places;
    });
    showStrideBanner(context, '已收藏地点：$name', level: BannerLevel.success);
  }

  Future<void> _onLoadSavedRoute(
    SavedRouteItem item, {
    bool autoPlay = false,
  }) async {
    final nextCfg = _config.copyWith(
      minSpeedMps: item.minSpeedMps,
      maxSpeedMps: item.maxSpeedMps,
      driftEnabled: item.driftEnabled,
      maxDriftMeters: item.maxDriftMeters,
      cadenceEnabled: item.cadenceEnabled,
      minCadenceSpm: item.minCadenceSpm,
      maxCadenceSpm: item.maxCadenceSpm,
      loopMode: item.loopMode,
    );
    setState(() {
      _tabIndex = 0;
      _mode = SimMode.route;
      _activeRouteId = item.id;
      _routeName = item.name;
      _rawRoutePoints = item.points;
      _smoothCorners = false;
      _routeDistanceMeters = item.totalDistanceMeters;
      _config = nextCfg;
    });
    await StrideBridge.saveConfig(nextCfg);
    await _syncOverlays();
    await StrideBridge.fitRouteBounds(item.points);
    if (autoPlay) {
      await StrideBridge.startRouteMock(item.name, item.points, nextCfg);
    }
  }

  Future<void> _onLoadSavedPlace(SavedPlaceItem item) async {
    final pt = GeoPoint(item.lat, item.lng);
    final wgs = await StrideBridge.bd09ToWgs84(item.lat, item.lng);
    if (!mounted) return;
    setState(() {
      _tabIndex = 0;
      _mode = SimMode.singlePoint;
      _activePlaceId = item.id;
      _singlePoint = pt;
      _singleWgsPoint = wgs;
      _singleAddress = item.name;
    });
    await _syncOverlays();
    await StrideBridge.moveCamera(item.lat, item.lng, zoom: 16.5);
    if (_snapshot.isRunning && _snapshot.mode == SimMode.singlePoint) {
      await StrideBridge.updateSinglePoint(pt);
    }
  }

  Future<void> _onStartStop() async {
    if (_snapshot.isRunning) {
      await StrideBridge.stopMock();
      return;
    }
    if (_mode == SimMode.singlePoint) {
      await StrideBridge.startSingleMock(_singlePoint, _config);
    } else {
      final pts = _effectiveRoutePoints;
      if (pts.length < 2) {
        if (!mounted) return;
        showStrideBanner(
          context,
          '请先在地图上点选至少 2 个路线途经点',
          level: BannerLevel.warning,
        );
        return;
      }
      await StrideBridge.startRouteMock(_routeName, pts, _config);
    }
  }

  Future<void> _refreshLibrary() async {
    final routes = await StrideBridge.listRoutes();
    final places = await StrideBridge.listPlaces();
    if (mounted) {
      setState(() {
        _savedRoutes = routes;
        _savedPlaces = places;
      });
    }
  }

  Future<RootStatus> _refreshRoot() async {
    final status = await StrideBridge.checkRootStatus();
    if (mounted) setState(() => _rootStatus = status);
    return status;
  }

  Future<void> _refreshBattery() async {
    final ok = await StrideBridge.isIgnoringBatteryOptimizations();
    if (mounted) setState(() => _batteryWhitelisted = ok);
  }

  void _onDestinationSelected(int index) {
    setState(() => _tabIndex = index);
    if (index == 1) {
      _refreshLibrary();
    } else if (index == 2) {
      _refreshRoot();
      _refreshBattery();
    }
  }

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;
    final dockInset = NavigationDock.insetOf(context);
    final mediaBottom = MediaQuery.paddingOf(context).bottom;
    final floatingOverSystemBar = (dockInset - mediaBottom).clamp(0.0, 140.0);

    return Surface(
      color: SurfaceLevel.page.colorOf(cs),
      child: Stack(
        fit: StackFit.expand,
        children: [
          BottomInsetScope(
            inset: floatingOverSystemBar,
            child: IndexedStack(
              index: _tabIndex,
              children: [
                MapPage(
                  config: _config,
                  snapshot: _snapshot,
                  rootStatus: _rootStatus,
                  currentMode: _mode,
                  singlePoint: _singlePoint,
                  singleAddress: _singleAddress,
                  singleWgsPoint: _singleWgsPoint,
                  routePoints: _rawRoutePoints,
                  smoothCorners: _smoothCorners,
                  routeName: _routeName,
                  routeDistanceMeters: _routeDistanceMeters,
                  savedRoutes: _savedRoutes,
                  savedPlaces: _savedPlaces,
                  activeRouteId: _activeRouteId,
                  activePlaceId: _activePlaceId,
                  onModeChanged: _onModeChanged,
                  onConfigChanged: _onConfigChanged,
                  onUndoPoint: _onUndoPoint,
                  onClearRoute: _onClearRoute,
                  onToggleSmoothCorners: _onToggleSmoothCorners,
                  onSaveRoute: _onSaveRoute,
                  onSaveCurrentPlace: _onSaveCurrentPlace,
                  onLoadSavedRoute: (r) =>
                      _onLoadSavedRoute(r, autoPlay: false),
                  onLoadSavedPlace: _onLoadSavedPlace,
                  onOpenLibrary: () {
                    setState(() => _tabIndex = 1);
                    _refreshLibrary();
                  },
                  onStartStop: _onStartStop,
                  onSelectSearchPoint: _onSelectSearchPoint,
                  onLocateMe: _locateMe,
                ),
                RoutesPage(
                  routes: _savedRoutes,
                  places: _savedPlaces,
                  onRefresh: _refreshLibrary,
                  onReplayRoute: (r) => _onLoadSavedRoute(r, autoPlay: true),
                  onSelectPlace: _onLoadSavedPlace,
                  onCreateRouteOnMap: () {
                    setState(() {
                      _tabIndex = 0;
                      _mode = SimMode.route;
                    });
                    _syncOverlays();
                  },
                  onPickPlaceOnMap: () {
                    setState(() {
                      _tabIndex = 0;
                      _mode = SimMode.singlePoint;
                    });
                    _syncOverlays();
                  },
                ),
                SettingsPage(
                  config: _config,
                  snapshot: _snapshot,
                  rootStatus: _rootStatus,
                  batteryWhitelisted: _batteryWhitelisted,
                  updateProgress: _updateProgress,
                  moduleProgress: _moduleProgress,
                  themeMode: widget.themeMode,
                  seedColor: widget.seedColor,
                  colorStyle: widget.colorStyle,
                  liquidGlass: widget.liquidGlass,
                  onConfigChanged: _onConfigChanged,
                  onRefreshRoot: _refreshRoot,
                  onRefreshBattery: _refreshBattery,
                  onThemeModeChanged: widget.onThemeModeChanged,
                  onSeedColorChanged: widget.onSeedColorChanged,
                  onColorStyleChanged: widget.onColorStyleChanged,
                  onLiquidGlassChanged: widget.onLiquidGlassChanged,
                ),
              ],
            ),
          ),
          // FlClash's authentic floating Liquid Glass NavigationDock
          Positioned(
            left: 0,
            right: 0,
            bottom: 0,
            child: NavigationDock(
              destinations: _destinations,
              selectedIndex: _tabIndex,
              onSelected: _onDestinationSelected,
            ),
          ),
        ],
      ),
    );
  }
}
