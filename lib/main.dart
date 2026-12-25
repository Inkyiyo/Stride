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
  int _updateProgressPercent = 0;

  GeoPoint _singlePoint = const GeoPoint(39.90923, 116.397428);
  GeoPoint _singleWgsPoint = const GeoPoint(39.9030, 116.3845);
  String _singleAddress = '正在定位...';

  List<GeoPoint> _routePoints = [];
  String _routeName = '自定义路线';
  double _routeDistanceMeters = 0.0;
  List<SavedRouteItem> _savedRoutes = [];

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
    if (!mounted) return;
    setState(() {
      _config = cfg;
      _rootStatus = root;
      _batteryWhitelisted = battery;
      _savedRoutes = routes;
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
      final pct = (event['percent'] as num?)?.toInt() ?? 0;
      if (mounted) setState(() => _updateProgressPercent = pct);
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
      setState(() {
        _singlePoint = pt;
        _singleWgsPoint = wgs;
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
      final next = [..._routePoints, pt];
      final dist = await StrideBridge.computeDistance(next);
      if (!mounted) return;
      setState(() {
        _routePoints = next;
        _routeDistanceMeters = dist;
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
      routePoints: _routePoints,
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
    if (_routePoints.isEmpty) return;
    final next = _routePoints.sublist(0, _routePoints.length - 1);
    final dist = await StrideBridge.computeDistance(next);
    if (!mounted) return;
    setState(() {
      _routePoints = next;
      _routeDistanceMeters = dist;
    });
    await _syncOverlays();
  }

  Future<void> _onClearRoute() async {
    setState(() {
      _routePoints = [];
      _routeName = '自定义路线';
      _routeDistanceMeters = 0.0;
    });
    await _syncOverlays();
  }

  Future<void> _onSnapRoad(bool walking) async {
    if (_routePoints.length < 2) return;
    final planned = await StrideBridge.planRoute(
      _routePoints.first,
      _routePoints.last,
      walking: walking,
    );
    if (!mounted) return;
    if (planned.length >= 2) {
      final dist = await StrideBridge.computeDistance(planned);
      if (!mounted) return;
      setState(() {
        _routePoints = planned;
        _routeDistanceMeters = dist;
      });
      await _syncOverlays();
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('已贴合${walking ? '步行' : '驾车'}道路（${planned.length} 个轨迹点）')),
      );
    } else {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('路线规划失败，请确认起终点在合理距离内')),
      );
    }
  }

  Future<void> _onSaveRoute(String name) async {
    await StrideBridge.saveRoute(name, _routePoints, _config);
    final routes = await StrideBridge.listRoutes();
    if (!mounted) return;
    setState(() {
      _routeName = name;
      _savedRoutes = routes;
    });
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text('已保存路线：$name')),
    );
  }

  Future<void> _onStartStop() async {
    if (_snapshot.isRunning) {
      await StrideBridge.stopMock();
      return;
    }
    if (_mode == SimMode.singlePoint) {
      await StrideBridge.startSingleMock(_singlePoint, _config);
    } else {
      if (_routePoints.length < 2) {
        if (!mounted) return;
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('请先在地图上点选至少 2 个路线途经点')),
        );
        return;
      }
      await StrideBridge.startRouteMock(_routeName, _routePoints, _config);
    }
  }

  Future<void> _onReplayRoute(SavedRouteItem item) async {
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
      _routeName = item.name;
      _routePoints = item.points;
      _routeDistanceMeters = item.totalDistanceMeters;
      _config = nextCfg;
    });
    await StrideBridge.saveConfig(nextCfg);
    await _syncOverlays();
    await StrideBridge.fitRouteBounds(item.points);
    await StrideBridge.startRouteMock(item.name, item.points, nextCfg);
  }

  Future<void> _refreshRoutes() async {
    final routes = await StrideBridge.listRoutes();
    if (mounted) setState(() => _savedRoutes = routes);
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
            routePoints: _routePoints,
            routeName: _routeName,
            routeDistanceMeters: _routeDistanceMeters,
            onModeChanged: _onModeChanged,
            onConfigChanged: _onConfigChanged,
            onUndoPoint: _onUndoPoint,
            onClearRoute: _onClearRoute,
            onSnapRoad: _onSnapRoad,
            onSaveRoute: _onSaveRoute,
            onStartStop: _onStartStop,
            onSelectSearchPoint: _onSelectSearchPoint,
            onLocateMe: _locateMe,
          ),
          RoutesPage(
            routes: _savedRoutes,
            onRefresh: _refreshRoutes,
            onReplayRoute: _onReplayRoute,
          ),
          SettingsPage(
            config: _config,
            snapshot: _snapshot,
            rootStatus: _rootStatus,
            batteryWhitelisted: _batteryWhitelisted,
            updateProgressPercent: _updateProgressPercent,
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
            blurSigma: 24,
            opacity: 0.78,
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
                    _refreshRoutes();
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
