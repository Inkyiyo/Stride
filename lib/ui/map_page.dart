import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';

class MapPage extends StatefulWidget {
  final SimConfig config;
  final SimSnapshot snapshot;
  final RootStatus rootStatus;
  final SimMode currentMode;
  final GeoPoint singlePoint;
  final String singleAddress;
  final GeoPoint singleWgsPoint;
  final List<GeoPoint> routePoints;
  final String routeName;
  final double routeDistanceMeters;
  final ValueChanged<SimMode> onModeChanged;
  final ValueChanged<SimConfig> onConfigChanged;
  final VoidCallback onUndoPoint;
  final VoidCallback onClearRoute;
  final Future<void> Function(bool walking) onSnapRoad;
  final Future<void> Function(String name) onSaveRoute;
  final VoidCallback onStartStop;
  final Future<void> Function(GeoPoint pt, String? label) onSelectSearchPoint;
  final VoidCallback onLocateMe;

  const MapPage({
    super.key,
    required this.config,
    required this.snapshot,
    required this.rootStatus,
    required this.currentMode,
    required this.singlePoint,
    required this.singleAddress,
    required this.singleWgsPoint,
    required this.routePoints,
    required this.routeName,
    required this.routeDistanceMeters,
    required this.onModeChanged,
    required this.onConfigChanged,
    required this.onUndoPoint,
    required this.onClearRoute,
    required this.onSnapRoad,
    required this.onSaveRoute,
    required this.onStartStop,
    required this.onSelectSearchPoint,
    required this.onLocateMe,
  });

  @override
  State<MapPage> createState() => _MapPageState();
}

class _MapPageState extends State<MapPage> {
  final TextEditingController _searchCtrl = TextEditingController();
  final FocusNode _searchFocus = FocusNode();
  Timer? _debounce;
  List<PlaceSuggestion> _suggestions = [];
  bool _searching = false;
  bool _isSatellite = false;
  bool _joystickOn = false;
  bool _snapping = false;

  @override
  void dispose() {
    _debounce?.cancel();
    _searchCtrl.dispose();
    _searchFocus.dispose();
    super.dispose();
  }

  void _onSearchTextChanged(String text) {
    _debounce?.cancel();
    final q = text.trim();
    if (q.isEmpty) {
      setState(() {
        _suggestions = [];
        _searching = false;
      });
      return;
    }

    // Check if user typed "lat,lng"
    final parts = q.split(RegExp(r'[,，\s]+')).where((e) => e.isNotEmpty).toList();
    if (parts.length == 2 &&
        double.tryParse(parts[0]) != null &&
        double.tryParse(parts[1]) != null) {
      setState(() {
        _suggestions = [];
        _searching = false;
      });
      return;
    }

    setState(() => _searching = true);
    _debounce = Timer(const Duration(milliseconds: 280), () async {
      try {
        final list = await StrideBridge.searchSuggestions(q);
        if (!mounted) return;
        setState(() {
          _suggestions = list;
          _searching = false;
        });
      } catch (_) {
        if (!mounted) return;
        setState(() => _searching = false);
      }
    });
  }

  Future<void> _onSearchSubmitted(String text) async {
    final q = text.trim();
    if (q.isEmpty) return;

    final parts = q.split(RegExp(r'[,，\s]+')).where((e) => e.isNotEmpty).toList();
    if (parts.length == 2) {
      final lat = double.tryParse(parts[0]);
      final lng = double.tryParse(parts[1]);
      if (lat != null && lng != null && lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180) {
        _searchFocus.unfocus();
        setState(() => _suggestions = []);
        await widget.onSelectSearchPoint(GeoPoint(lat, lng), '自定义坐标');
        return;
      }
    }

    if (_suggestions.isNotEmpty) {
      await _pickSuggestion(_suggestions.first);
    } else {
      final list = await StrideBridge.searchSuggestions(q);
      if (!mounted) return;
      if (list.isNotEmpty) {
        setState(() => _suggestions = list);
      } else {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('未找到匹配地点，请尝试输入城市+关键词')),
        );
      }
    }
  }

  Future<void> _pickSuggestion(PlaceSuggestion s) async {
    _searchFocus.unfocus();
    _searchCtrl.text = s.key;
    setState(() => _suggestions = []);
    await widget.onSelectSearchPoint(GeoPoint(s.lat, s.lng), s.key);
  }

  Future<void> _showSaveDialog() async {
    if (widget.routePoints.length < 2) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('请先在地图上添加至少 2 个途经点')),
      );
      return;
    }
    final ctrl = TextEditingController(text: widget.routeName);
    final name = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('保存模拟路线'),
        content: TextField(
          controller: ctrl,
          autofocus: true,
          decoration: const InputDecoration(
            labelText: '路线名称',
            hintText: '例如：第一田径场 5 公里',
            border: OutlineInputBorder(),
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('取消')),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, ctrl.text.trim()),
            child: const Text('保存'),
          ),
        ],
      ),
    );
    if (name != null && name.isNotEmpty) {
      await widget.onSaveRoute(name);
    }
  }

  void _openParamsSheet() {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      showDragHandle: true,
      builder: (ctx) => _ParamsBottomSheet(
        initialConfig: widget.config,
        rootStatus: widget.rootStatus,
        onChanged: widget.onConfigChanged,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    final snap = widget.snapshot;
    final isRoute = widget.currentMode == SimMode.route;

    return Stack(
      children: [
        // 1. Native Baidu Map PlatformView
        const Positioned.fill(
          child: AndroidView(
            viewType: 'stride_baidu_map',
            layoutDirection: TextDirection.ltr,
            creationParamsCodec: StandardMessageCodec(),
          ),
        ),

        // 2. Top Floating Search Bar + Live Autocomplete + Mode Switcher + Telemetry HUD
        SafeArea(
          bottom: false,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(12, 8, 12, 0),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                // FlClash-style Pill Search Bar
                Material(
                  elevation: 3,
                  shadowColor: Colors.black26,
                  borderRadius: BorderRadius.circular(26),
                  color: cs.surface,
                  child: TextField(
                    controller: _searchCtrl,
                    focusNode: _searchFocus,
                    onChanged: _onSearchTextChanged,
                    onSubmitted: _onSearchSubmitted,
                    textInputAction: TextInputAction.search,
                    decoration: InputDecoration(
                      hintText: '搜索地点、学校、公园或输入 纬度,经度',
                      hintStyle: TextStyle(fontSize: 14, color: cs.onSurfaceVariant),
                      prefixIcon: Icon(Icons.search_rounded, color: cs.primary),
                      suffixIcon: _searching
                          ? const Padding(
                              padding: EdgeInsets.all(12),
                              child: SizedBox(
                                width: 18,
                                height: 18,
                                child: CircularProgressIndicator(strokeWidth: 2),
                              ),
                            )
                          : (_searchCtrl.text.isNotEmpty
                              ? IconButton(
                                  icon: const Icon(Icons.close_rounded, size: 20),
                                  onPressed: () {
                                    _searchCtrl.clear();
                                    setState(() => _suggestions = []);
                                  },
                                )
                              : null),
                      border: InputBorder.none,
                      contentPadding: const EdgeInsets.symmetric(vertical: 13, horizontal: 16),
                    ),
                  ),
                ),

                // Live Autocomplete Suggestions Dropdown
                if (_suggestions.isNotEmpty)
                  Container(
                    margin: const EdgeInsets.only(top: 6),
                    constraints: const BoxConstraints(maxHeight: 260),
                    decoration: BoxDecoration(
                      color: cs.surface,
                      borderRadius: BorderRadius.circular(18),
                      boxShadow: const [
                        BoxShadow(color: Colors.black26, blurRadius: 12, offset: Offset(0, 4)),
                      ],
                    ),
                    child: ClipRRect(
                      borderRadius: BorderRadius.circular(18),
                      child: ListView.separated(
                        padding: const EdgeInsets.symmetric(vertical: 4),
                        shrinkWrap: true,
                        itemCount: _suggestions.length,
                        separatorBuilder: (_, __) => Divider(
                          height: 1,
                          indent: 48,
                          color: cs.outlineVariant.withValues(alpha: 0.5),
                        ),
                        itemBuilder: (_, idx) {
                          final item = _suggestions[idx];
                          return ListTile(
                            dense: true,
                            leading: CircleAvatar(
                              radius: 16,
                              backgroundColor: cs.primaryContainer,
                              child: Icon(Icons.place_rounded, size: 18, color: cs.onPrimaryContainer),
                            ),
                            title: Text(
                              item.key,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 14),
                            ),
                            subtitle: item.subtitle.isNotEmpty
                                ? Text(
                                    item.subtitle,
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant),
                                  )
                                : null,
                            trailing: Icon(Icons.north_west_rounded, size: 16, color: cs.onSurfaceVariant),
                            onTap: () => _pickSuggestion(item),
                          );
                        },
                      ),
                    ),
                  ),

                // Clear Mode Switcher Row (hidden while suggestions dropdown is open)
                if (_suggestions.isEmpty) ...[
                  const SizedBox(height: 8),
                  Row(
                    children: [
                      Expanded(
                        child: Material(
                          elevation: 2,
                          shadowColor: Colors.black12,
                          borderRadius: BorderRadius.circular(22),
                          color: cs.surface,
                          child: SegmentedButton<SimMode>(
                            segments: const [
                              ButtonSegment<SimMode>(
                                value: SimMode.singlePoint,
                                label: Text('单点模拟', style: TextStyle(fontWeight: FontWeight.w600)),
                                icon: Icon(Icons.my_location_rounded, size: 18),
                              ),
                              ButtonSegment<SimMode>(
                                value: SimMode.route,
                                label: Text('路线模拟', style: TextStyle(fontWeight: FontWeight.w600)),
                                icon: Icon(Icons.route_rounded, size: 18),
                              ),
                            ],
                            selected: {widget.currentMode},
                            onSelectionChanged: (set) => widget.onModeChanged(set.first),
                            style: ButtonStyle(
                              visualDensity: VisualDensity.compact,
                              tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                              backgroundColor: WidgetStateProperty.resolveWith((states) {
                                if (states.contains(WidgetState.selected)) return cs.primary;
                                return cs.surface;
                              }),
                              foregroundColor: WidgetStateProperty.resolveWith((states) {
                                if (states.contains(WidgetState.selected)) return cs.onPrimary;
                                return cs.onSurface;
                              }),
                              side: WidgetStateProperty.all(
                                BorderSide(color: cs.outlineVariant.withValues(alpha: 0.6)),
                              ),
                            ),
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      // Run Mode Status Chip
                      Material(
                        elevation: 2,
                        borderRadius: BorderRadius.circular(20),
                        color: widget.config.runMode == RunModeType.root
                            ? cs.tertiaryContainer
                            : cs.secondaryContainer,
                        child: Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
                          child: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              Icon(
                                widget.config.runMode == RunModeType.root
                                    ? Icons.shield_rounded
                                    : Icons.developer_mode_rounded,
                                size: 14,
                                color: widget.config.runMode == RunModeType.root
                                    ? cs.onTertiaryContainer
                                    : cs.onSecondaryContainer,
                              ),
                              const SizedBox(width: 4),
                              Text(
                                widget.config.runMode == RunModeType.root ? 'ROOT' : 'NOROOT',
                                style: TextStyle(
                                  fontSize: 11,
                                  fontWeight: FontWeight.bold,
                                  color: widget.config.runMode == RunModeType.root
                                      ? cs.onTertiaryContainer
                                      : cs.onSecondaryContainer,
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ],
                  ),

                  // Contextual Operation Hint Pill
                  if (!snap.isRunning)
                    Container(
                      margin: const EdgeInsets.only(top: 6),
                      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
                      decoration: BoxDecoration(
                        color: cs.surface.withValues(alpha: 0.92),
                        borderRadius: BorderRadius.circular(14),
                        border: Border.all(color: cs.primary.withValues(alpha: 0.25)),
                      ),
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(
                            isRoute ? Icons.touch_app_rounded : Icons.pin_drop_rounded,
                            size: 14,
                            color: cs.primary,
                          ),
                          const SizedBox(width: 6),
                          Text(
                            isRoute
                                ? '路线模式：依次点击地图添加途经点（已选 ${widget.routePoints.length} 个）'
                                : '单点模式：点击地图任意位置设为虚拟定位',
                            style: TextStyle(
                              fontSize: 11.5,
                              fontWeight: FontWeight.w500,
                              color: cs.onSurface,
                            ),
                          ),
                        ],
                      ),
                    ),

                  // Live Telemetry HUD Card while running
                  if (snap.isRunning) _buildTelemetryCard(context, snap),
                ],
              ],
            ),
          ),
        ),

        // 3. Right Floating Map Tools (Locate / Satellite / Joystick)
        Positioned(
          right: 12,
          bottom: isRoute ? 186 : 138,
          child: Column(
            children: [
              _MapToolButton(
                icon: Icons.my_location_rounded,
                tooltip: '定位当前位置',
                active: false,
                onTap: widget.onLocateMe,
              ),
              const SizedBox(height: 8),
              _MapToolButton(
                icon: _isSatellite ? Icons.map_rounded : Icons.satellite_alt_rounded,
                tooltip: _isSatellite ? '普通地图' : '卫星地图',
                active: _isSatellite,
                onTap: () {
                  setState(() => _isSatellite = !_isSatellite);
                  StrideBridge.setSatellite(_isSatellite);
                },
              ),
              const SizedBox(height: 8),
              _MapToolButton(
                icon: Icons.gamepad_rounded,
                tooltip: '悬浮摇杆',
                active: _joystickOn,
                onTap: () async {
                  final on = await StrideBridge.toggleJoystick();
                  if (!mounted) return;
                  setState(() => _joystickOn = on);
                },
              ),
            ],
          ),
        ),

        // 4. Bottom FlClash-Style Action Dock
        Positioned(
          left: 12,
          right: 12,
          bottom: 10,
          child: Material(
            elevation: 6,
            shadowColor: Colors.black26,
            borderRadius: BorderRadius.circular(22),
            color: cs.surface,
            child: Padding(
              padding: const EdgeInsets.fromLTRB(14, 12, 14, 12),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      CircleAvatar(
                        radius: 18,
                        backgroundColor: isRoute ? cs.primaryContainer : cs.secondaryContainer,
                        child: Icon(
                          isRoute ? Icons.route_rounded : Icons.location_on_rounded,
                          size: 20,
                          color: isRoute ? cs.onPrimaryContainer : cs.onSecondaryContainer,
                        ),
                      ),
                      const SizedBox(width: 10),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              isRoute
                                  ? '${widget.routeName} (${widget.routePoints.length}点)'
                                  : widget.singleAddress,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 14),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              isRoute
                                  ? '里程 ${formatDistance(widget.routeDistanceMeters)} · ${widget.config.minSpeedMps.toStringAsFixed(1)}~${widget.config.maxSpeedMps.toStringAsFixed(1)} m/s${widget.config.driftEnabled ? ' · 偏移±${widget.config.maxDriftMeters.toStringAsFixed(1)}m' : ''}'
                                  : 'WGS84: ${widget.singleWgsPoint.lat.toStringAsFixed(5)}, ${widget.singleWgsPoint.lng.toStringAsFixed(5)}',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: TextStyle(fontSize: 11.5, color: cs.onSurfaceVariant),
                            ),
                          ],
                        ),
                      ),
                      const SizedBox(width: 6),
                      IconButton.filledTonal(
                        onPressed: _openParamsSheet,
                        tooltip: '模拟参数',
                        icon: const Icon(Icons.tune_rounded, size: 20),
                      ),
                      const SizedBox(width: 6),
                      FilledButton.icon(
                        onPressed: widget.onStartStop,
                        style: FilledButton.styleFrom(
                          backgroundColor: snap.isRunning ? cs.error : cs.primary,
                          foregroundColor: snap.isRunning ? cs.onError : cs.onPrimary,
                          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
                        ),
                        icon: Icon(
                          snap.isRunning ? Icons.stop_rounded : Icons.play_arrow_rounded,
                          size: 20,
                        ),
                        label: Text(
                          snap.isRunning ? '停止' : '开始',
                          style: const TextStyle(fontWeight: FontWeight.w700),
                        ),
                      ),
                    ],
                  ),

                  // Route Quick Editing Row
                  if (isRoute) ...[
                    const SizedBox(height: 10),
                    SingleChildScrollView(
                      scrollDirection: Axis.horizontal,
                      child: Row(
                        children: [
                          _QuickActionChip(
                            icon: Icons.undo_rounded,
                            label: '撤销',
                            onTap: widget.routePoints.isNotEmpty ? widget.onUndoPoint : null,
                          ),
                          const SizedBox(width: 6),
                          _QuickActionChip(
                            icon: Icons.delete_sweep_rounded,
                            label: '清空',
                            onTap: widget.routePoints.isNotEmpty ? widget.onClearRoute : null,
                          ),
                          const SizedBox(width: 6),
                          _QuickActionChip(
                            icon: Icons.directions_walk_rounded,
                            label: _snapping ? '规划中...' : '步行贴路',
                            tonal: true,
                            onTap: !_snapping && widget.routePoints.length >= 2
                                ? () async {
                                    setState(() => _snapping = true);
                                    await widget.onSnapRoad(true);
                                    if (mounted) setState(() => _snapping = false);
                                  }
                                : null,
                          ),
                          const SizedBox(width: 6),
                          _QuickActionChip(
                            icon: Icons.directions_car_rounded,
                            label: '驾车贴路',
                            tonal: true,
                            onTap: !_snapping && widget.routePoints.length >= 2
                                ? () async {
                                    setState(() => _snapping = true);
                                    await widget.onSnapRoad(false);
                                    if (mounted) setState(() => _snapping = false);
                                  }
                                : null,
                          ),
                          const SizedBox(width: 6),
                          _QuickActionChip(
                            icon: Icons.bookmark_add_rounded,
                            label: '保存路线',
                            tonal: true,
                            onTap: widget.routePoints.length >= 2 ? _showSaveDialog : null,
                          ),
                        ],
                      ),
                    ),
                  ],
                ],
              ),
            ),
          ),
        ),
      ],
    );
  }

  Widget _buildTelemetryCard(BuildContext context, SimSnapshot snap) {
    final cs = Theme.of(context).colorScheme;
    final pct = (snap.progress * 100).clamp(0, 100).toInt();

    return Container(
      margin: const EdgeInsets.only(top: 8),
      padding: const EdgeInsets.fromLTRB(12, 10, 12, 8),
      decoration: BoxDecoration(
        color: cs.inverseSurface.withValues(alpha: 0.92),
        borderRadius: BorderRadius.circular(16),
        boxShadow: const [BoxShadow(color: Colors.black26, blurRadius: 8)],
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Row(
            children: [
              Container(
                width: 8,
                height: 8,
                decoration: BoxDecoration(
                  color: snap.isPaused ? Colors.amber : Colors.greenAccent,
                  shape: BoxShape.circle,
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  snap.mode == SimMode.route
                      ? '${snap.routeName} · $pct% (${formatDistance(snap.distanceTraveledMeters)}/${formatDistance(snap.totalDistanceMeters)})'
                      : '单点模拟运行中',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: TextStyle(
                    color: cs.onInverseSurface,
                    fontWeight: FontWeight.w600,
                    fontSize: 12.5,
                  ),
                ),
              ),
              SizedBox(
                height: 28,
                child: FilledButton.tonal(
                  onPressed: () => StrideBridge.togglePause(),
                  style: FilledButton.styleFrom(
                    padding: const EdgeInsets.symmetric(horizontal: 10),
                  ),
                  child: Text(
                    snap.isPaused ? '继续' : '暂停',
                    style: const TextStyle(fontSize: 11.5),
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Row(
            children: [
              Text(
                '速度 ${snap.speedMps.toStringAsFixed(2)} m/s (${formatPace(snap.speedMps)})',
                style: TextStyle(color: cs.onInverseSurface.withValues(alpha: 0.85), fontSize: 11.5),
              ),
              const SizedBox(width: 10),
              Text(
                '偏移 ${snap.driftMeters >= 0 ? '+' : ''}${snap.driftMeters.toStringAsFixed(1)}m',
                style: TextStyle(color: cs.onInverseSurface.withValues(alpha: 0.85), fontSize: 11.5),
              ),
              if (snap.cadenceSpm > 0) ...[
                const SizedBox(width: 10),
                Text(
                  '步频 ${snap.cadenceSpm} (${snap.totalSteps}步)',
                  style: const TextStyle(color: Colors.lightGreenAccent, fontSize: 11.5),
                ),
              ],
            ],
          ),
          if (snap.mode == SimMode.route)
            SliderTheme(
              data: SliderTheme.of(context).copyWith(
                trackHeight: 3,
                thumbShape: const RoundSliderThumbShape(enabledThumbRadius: 6),
                overlayShape: const RoundSliderOverlayShape(overlayRadius: 12),
              ),
              child: Slider(
                value: snap.progress.clamp(0.0, 1.0),
                onChanged: (v) => StrideBridge.seekRoute(v),
              ),
            ),
        ],
      ),
    );
  }
}

class _MapToolButton extends StatelessWidget {
  final IconData icon;
  final String tooltip;
  final bool active;
  final VoidCallback onTap;

  const _MapToolButton({
    required this.icon,
    required this.tooltip,
    required this.active,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Material(
      elevation: 3,
      shape: const CircleBorder(),
      color: active ? cs.primary : cs.surface,
      child: InkWell(
        customBorder: const CircleBorder(),
        onTap: onTap,
        child: Tooltip(
          message: tooltip,
          child: SizedBox(
            width: 44,
            height: 44,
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

class _QuickActionChip extends StatelessWidget {
  final IconData icon;
  final String label;
  final bool tonal;
  final VoidCallback? onTap;

  const _QuickActionChip({
    required this.icon,
    required this.label,
    this.tonal = false,
    this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    final enabled = onTap != null;
    return ActionChip(
      avatar: Icon(
        icon,
        size: 16,
        color: !enabled
            ? cs.onSurface.withValues(alpha: 0.35)
            : (tonal ? cs.onSecondaryContainer : cs.primary),
      ),
      label: Text(
        label,
        style: TextStyle(
          fontSize: 12,
          fontWeight: FontWeight.w600,
          color: !enabled
              ? cs.onSurface.withValues(alpha: 0.35)
              : (tonal ? cs.onSecondaryContainer : cs.onSurface),
        ),
      ),
      backgroundColor: tonal && enabled ? cs.secondaryContainer : cs.surfaceContainerLow,
      side: BorderSide(color: cs.outlineVariant.withValues(alpha: 0.5)),
      visualDensity: VisualDensity.compact,
      onPressed: onTap,
    );
  }
}

class _ParamsBottomSheet extends StatefulWidget {
  final SimConfig initialConfig;
  final RootStatus rootStatus;
  final ValueChanged<SimConfig> onChanged;

  const _ParamsBottomSheet({
    required this.initialConfig,
    required this.rootStatus,
    required this.onChanged,
  });

  @override
  State<_ParamsBottomSheet> createState() => _ParamsBottomSheetState();
}

class _ParamsBottomSheetState extends State<_ParamsBottomSheet> {
  late SimConfig _cfg;

  @override
  void initState() {
    super.initState();
    _cfg = widget.initialConfig;
  }

  void _update(SimConfig next) {
    setState(() => _cfg = next);
    widget.onChanged(next);
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return DraggableScrollableSheet(
      expand: false,
      initialChildSize: 0.68,
      minChildSize: 0.45,
      maxChildSize: 0.9,
      builder: (_, scrollCtrl) => ListView(
        controller: scrollCtrl,
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
        children: [
          Text(
            '模拟参数配置',
            style: Theme.of(context).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold),
          ),
          const SizedBox(height: 12),

          // Card 1: Speed Fluctuation
          _SectionCard(
            title: '速度范围浮动',
            subtitle:
                '${_cfg.minSpeedMps.toStringAsFixed(1)} ~ ${_cfg.maxSpeedMps.toStringAsFixed(1)} m/s  (${formatPace(_cfg.maxSpeedMps)} ~ ${formatPace(_cfg.minSpeedMps)})',
            icon: Icons.speed_rounded,
            child: Column(
              children: [
                RangeSlider(
                  min: 0.4,
                  max: 20.0,
                  divisions: 98,
                  values: RangeValues(
                    _cfg.minSpeedMps.clamp(0.4, 20.0),
                    _cfg.maxSpeedMps.clamp(0.4, 20.0),
                  ),
                  onChanged: (v) => _update(_cfg.copyWith(minSpeedMps: v.start, maxSpeedMps: v.end)),
                ),
                Wrap(
                  spacing: 8,
                  runSpacing: 6,
                  children: [
                    _PresetChip('步行', 1.0, 1.6, _cfg, _update),
                    _PresetChip('慢跑', 2.4, 3.4, _cfg, _update),
                    _PresetChip('快跑', 3.6, 4.8, _cfg, _update),
                    _PresetChip('骑行', 5.0, 7.6, _cfg, _update),
                    _PresetChip('驾车', 11.0, 16.0, _cfg, _update),
                  ],
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),

          // Card 2: Random Lateral Drift
          _SectionCard(
            title: '路线随机小幅偏移',
            subtitle: _cfg.driftEnabled
                ? '在原路线两侧 ±${_cfg.maxDriftMeters.toStringAsFixed(1)} 米内平滑摆动'
                : '已关闭（严格沿原路线移动）',
            icon: Icons.waves_rounded,
            trailing: Switch(
              value: _cfg.driftEnabled,
              onChanged: (v) => _update(_cfg.copyWith(driftEnabled: v)),
            ),
            child: _cfg.driftEnabled
                ? Slider(
                    min: 0.5,
                    max: 15.0,
                    divisions: 29,
                    value: _cfg.maxDriftMeters.clamp(0.5, 15.0),
                    label: '±${_cfg.maxDriftMeters.toStringAsFixed(1)} m',
                    onChanged: (v) => _update(_cfg.copyWith(maxDriftMeters: v)),
                  )
                : const SizedBox.shrink(),
          ),
          const SizedBox(height: 12),

          // Card 3: Loop Mode
          _SectionCard(
            title: '路线循环方式',
            subtitle: '控制到达路线终点后的行为',
            icon: Icons.repeat_rounded,
            child: Padding(
              padding: const EdgeInsets.only(top: 8),
              child: SegmentedButton<LoopModeType>(
                segments: const [
                  ButtonSegment(value: LoopModeType.once, label: Text('单次')),
                  ButtonSegment(value: LoopModeType.loop, label: Text('循环')),
                  ButtonSegment(value: LoopModeType.pingPong, label: Text('往返')),
                ],
                selected: {_cfg.loopMode},
                onSelectionChanged: (s) => _update(_cfg.copyWith(loopMode: s.first)),
              ),
            ),
          ),
          const SizedBox(height: 12),

          // Card 4: Step Cadence (ROOT Mode)
          _SectionCard(
            title: '模拟步频（ROOT 模式）',
            subtitle: _cfg.cadenceEnabled
                ? '${_cfg.minCadenceSpm} ~ ${_cfg.maxCadenceSpm} 步/分'
                : (_cfg.runMode == RunModeType.root ? '已关闭' : '需在设置中开启 ROOT / LSPosed 模式'),
            icon: Icons.directions_run_rounded,
            trailing: Switch(
              value: _cfg.cadenceEnabled,
              onChanged: (v) => _update(_cfg.copyWith(cadenceEnabled: v)),
            ),
            child: _cfg.cadenceEnabled
                ? Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      RangeSlider(
                        min: 80,
                        max: 220,
                        divisions: 28,
                        values: RangeValues(
                          _cfg.minCadenceSpm.toDouble().clamp(80, 220),
                          _cfg.maxCadenceSpm.toDouble().clamp(80, 220),
                        ),
                        onChanged: (v) => _update(
                          _cfg.copyWith(
                            minCadenceSpm: v.start.round(),
                            maxCadenceSpm: v.end.round(),
                          ),
                        ),
                      ),
                      if (_cfg.runMode != RunModeType.root || !widget.rootStatus.xposedActive)
                        Container(
                          padding: const EdgeInsets.all(10),
                          decoration: BoxDecoration(
                            color: cs.errorContainer.withValues(alpha: 0.6),
                            borderRadius: BorderRadius.circular(10),
                          ),
                          child: Text(
                            '提示：当前未激活 LSPosed 模块或未切换 ROOT 模式，开启后将在“设置”中引导配置。',
                            style: TextStyle(fontSize: 11.5, color: cs.onErrorContainer),
                          ),
                        ),
                    ],
                  )
                : const SizedBox.shrink(),
          ),
        ],
      ),
    );
  }
}

class _SectionCard extends StatelessWidget {
  final String title;
  final String subtitle;
  final IconData icon;
  final Widget? trailing;
  final Widget child;

  const _SectionCard({
    required this.title,
    required this.subtitle,
    required this.icon,
    this.trailing,
    required this.child,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: cs.surfaceContainerLow,
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: cs.outlineVariant.withValues(alpha: 0.45)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(icon, size: 20, color: cs.primary),
              const SizedBox(width: 8),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(title, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 14)),
                    Text(subtitle, style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant)),
                  ],
                ),
              ),
              if (trailing != null) trailing!,
            ],
          ),
          child,
        ],
      ),
    );
  }
}

class _PresetChip extends StatelessWidget {
  final String label;
  final double minV;
  final double maxV;
  final SimConfig cfg;
  final ValueChanged<SimConfig> onUpdate;

  const _PresetChip(this.label, this.minV, this.maxV, this.cfg, this.onUpdate);

  @override
  Widget build(BuildContext context) {
    return ActionChip(
      label: Text(label, style: const TextStyle(fontSize: 12)),
      visualDensity: VisualDensity.compact,
      onPressed: () => onUpdate(cfg.copyWith(minSpeedMps: minV, maxSpeedMps: maxV)),
    );
  }
}
