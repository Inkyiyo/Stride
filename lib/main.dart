import 'dart:async';
import 'package:flutter/material.dart';
import 'models/stride_models.dart';
import 'services/stride_bridge.dart';
import 'ui/glass_widgets.dart';
import 'ui/map_page.dart';
import 'ui/onboarding_page.dart';
import 'ui/routes_page.dart';
import 'ui/settings_page.dart';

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
  Color _seedColor = const Color(0xFF2563EB);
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
    return MaterialApp(
      title: 'Stride',
      debugShowCheckedModeBanner: false,
      themeMode: _themeMode,
      theme: ThemeData(
        useMaterial3: true,
        colorScheme: ColorScheme.fromSeed(
          seedColor: _seedColor,
          brightness: Brightness.light,
        ),
      ),
      darkTheme: ThemeData(
        useMaterial3: true,
        colorScheme: ColorScheme.fromSeed(
          seedColor: _seedColor,
          brightness: Brightness.dark,
        ),
      ),
      home: _onboardingDone == null
          ? const Scaffold(body: Center(child: CircularProgressIndicator()))
          : (_onboardingDone == false
              ? OnboardingPage(
                  onFinished: () => setState(() => _onboardingDone = true),
                )
              : StrideHomeShell(
                  themeMode: _themeMode,
                  seedColor: _seedColor,
                  onThemeModeChanged: (m) => setState(() => _themeMode = m),
                  onSeedColorChanged: (c) => setState(() => _seedColor = c),
                )),
    );
  }
}

class StrideHomeShell extends StatefulWidget {
  final ThemeMode themeMode;
  final Color seedColor;
  final ValueChanged<ThemeMode> onThemeModeChanged;
  final ValueChanged<Color> onSeedColorChanged;

  const StrideHomeShell({
    super.key,
    required this.themeMode,
    required this.seedColor,
    required this.onThemeModeChanged,
    required this.onSeedColorChanged,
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
      final fileName = event['fileName']?.toString() ?? _moduleProgress.value.fileName;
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
    showDialog<void>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('需要模拟位置权限'),
        content: Text(msg),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('取消')),
          FilledButton(
            onPressed: () {
              Navigator.pop(ctx);
              StrideBridge.openDeveloperOptions();
            },
            child: const Text('打开开发者选项'),
          ),
        ],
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
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text('已保存路线：$name')),
    );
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
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text('已收藏地点：$name')),
    );
  }

  Future<void> _onLoadSavedRoute(SavedRouteItem item, {bool autoPlay = false}) async {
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
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('请先在地图上点选至少 2 个路线途经点')),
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

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;

    return Scaffold(
      extendBody: true,
      body: IndexedStack(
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
            onLoadSavedRoute: (r) => _onLoadSavedRoute(r, autoPlay: false),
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
            onConfigChanged: _onConfigChanged,
            onRefreshRoot: _refreshRoot,
            onRefreshBattery: _refreshBattery,
            onThemeModeChanged: widget.onThemeModeChanged,
            onSeedColorChanged: widget.onSeedColorChanged,
          ),
        ],
      ),
      bottomNavigationBar: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 0, 20, 10),
          child: GlassSurface(
            borderRadius: 28,
            blurSigma: 12,
            opacity: 0.80,
            padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceAround,
              children: [
                _GlassNavItem(
                  icon: Icons.map_outlined,
                  activeIcon: Icons.map_rounded,
                  label: '地图',
                  selected: _tabIndex == 0,
                  onTap: () => setState(() => _tabIndex = 0),
                  colorScheme: cs,
                ),
                _GlassNavItem(
                  icon: Icons.route_outlined,
                  activeIcon: Icons.route_rounded,
                  label: '路线库',
                  selected: _tabIndex == 1,
                  onTap: () {
                    setState(() => _tabIndex = 1);
                    _refreshLibrary();
                  },
                  colorScheme: cs,
                ),
                _GlassNavItem(
                  icon: Icons.tune_outlined,
                  activeIcon: Icons.tune_rounded,
                  label: '设置',
                  selected: _tabIndex == 2,
                  onTap: () {
                    setState(() => _tabIndex = 2);
                    _refreshRoot();
                    _refreshBattery();
                  },
                  colorScheme: cs,
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _GlassNavItem extends StatelessWidget {
  final IconData icon;
  final IconData activeIcon;
  final String label;
  final bool selected;
  final VoidCallback onTap;
  final ColorScheme colorScheme;

  const _GlassNavItem({
    required this.icon,
    required this.activeIcon,
    required this.label,
    required this.selected,
    required this.onTap,
    required this.colorScheme,
  });

  @override
  Widget build(BuildContext context) {
    return Expanded(
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: onTap,
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 220),
          curve: Curves.easeOutCubic,
          padding: const EdgeInsets.symmetric(vertical: 8),
          decoration: BoxDecoration(
            color: selected ? colorScheme.primary.withValues(alpha: 0.16) : Colors.transparent,
            borderRadius: BorderRadius.circular(22),
          ),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              Icon(
                selected ? activeIcon : icon,
                size: 21,
                color: selected ? colorScheme.primary : colorScheme.onSurfaceVariant,
              ),
              const SizedBox(width: 6),
              Text(
                label,
                style: TextStyle(
                  fontSize: 13,
                  fontWeight: selected ? FontWeight.w800 : FontWeight.w500,
                  color: selected ? colorScheme.primary : colorScheme.onSurfaceVariant,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
