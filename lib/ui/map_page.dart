import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';
import 'glass_widgets.dart';

class MapPage extends StatefulWidget {
  final SimConfig config;
  final SimSnapshot snapshot;
  final RootStatus rootStatus;
  final SimMode currentMode;
  final GeoPoint singlePoint;
  final String singleAddress;
  final GeoPoint singleWgsPoint;
  final List<GeoPoint> routePoints;
  final bool smoothCorners;
  final String routeName;
  final double routeDistanceMeters;
  final List<SavedRouteItem> savedRoutes;
  final List<SavedPlaceItem> savedPlaces;
  final int? activeRouteId;
  final int? activePlaceId;
  final ValueChanged<SimMode> onModeChanged;
  final ValueChanged<SimConfig> onConfigChanged;
  final VoidCallback onUndoPoint;
  final VoidCallback onClearRoute;
  final ValueChanged<bool> onToggleSmoothCorners;
  final Future<void> Function(String name) onSaveRoute;
  final Future<void> Function(String name) onSaveCurrentPlace;
  final ValueChanged<SavedRouteItem> onLoadSavedRoute;
  final ValueChanged<SavedPlaceItem> onLoadSavedPlace;
  final VoidCallback onOpenLibrary;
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
    required this.smoothCorners,
    required this.routeName,
    required this.routeDistanceMeters,
    required this.savedRoutes,
    required this.savedPlaces,
    required this.activeRouteId,
    required this.activePlaceId,
    required this.onModeChanged,
    required this.onConfigChanged,
    required this.onUndoPoint,
    required this.onClearRoute,
    required this.onToggleSmoothCorners,
    required this.onSaveRoute,
    required this.onSaveCurrentPlace,
    required this.onLoadSavedRoute,
    required this.onLoadSavedPlace,
    required this.onOpenLibrary,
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
    _debounce = Timer(const Duration(milliseconds: 260), () async {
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

  Future<void> _showSaveRouteDialog() async {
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

  Future<void> _showSavePlaceDialog() async {
    final defaultName = widget.singleAddress == '正在定位...' ? '收藏地点' : widget.singleAddress;
    final ctrl = TextEditingController(text: defaultName);
    final name = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('收藏当前地点'),
        content: TextField(
          controller: ctrl,
          autofocus: true,
          decoration: const InputDecoration(
            labelText: '地点名称',
            hintText: '例如：学校操场 / 公司打卡点',
            border: OutlineInputBorder(),
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('取消')),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, ctrl.text.trim()),
            child: const Text('收藏'),
          ),
        ],
      ),
    );
    if (name != null && name.isNotEmpty) {
      await widget.onSaveCurrentPlace(name);
    }
  }

  void _openParamsSheet() {
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      backgroundColor: Colors.transparent,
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
    // Scaffold(extendBody: true) already includes bottomNavigationBar height in padding.bottom
    final bottomNavClearance = MediaQuery.of(context).padding.bottom + 10.0;

    return SizedBox.expand(
      child: Stack(
        fit: StackFit.expand,
        children: [
          // 1. Fullscreen Baidu TextureMapView
          const Positioned.fill(
            child: AndroidView(
              viewType: 'stride_baidu_map',
              layoutDirection: TextDirection.ltr,
              creationParamsCodec: StandardMessageCodec(),
            ),
          ),

          // 2. Top Floating Glass Search Bar + Autocomplete + Mode Switcher + Telemetry HUD
          Positioned(
            top: 0,
            left: 0,
            right: 0,
            child: SafeArea(
              bottom: false,
              child: Padding(
                padding: const EdgeInsets.fromLTRB(12, 8, 12, 0),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    GlassSurface(
                      borderRadius: 26,
                      blurSigma: 12,
                      opacity: 0.80,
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

                    if (_suggestions.isNotEmpty)
                      GlassSurface(
                        margin: const EdgeInsets.only(top: 6),
                        borderRadius: 20,
                        blurSigma: 14,
                        opacity: 0.86,
                        child: ConstrainedBox(
                          constraints: const BoxConstraints(maxHeight: 260),
                          child: ListView.separated(
                            padding: const EdgeInsets.symmetric(vertical: 4),
                            shrinkWrap: true,
                            itemCount: _suggestions.length,
                            separatorBuilder: (_, __) => Divider(
                              height: 1,
                              indent: 52,
                              color: cs.outlineVariant.withValues(alpha: 0.35),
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

                    if (_suggestions.isEmpty) ...[
                      const SizedBox(height: 8),
                      Row(
                        children: [
                          Expanded(
                            child: GlassSurface(
                              borderRadius: 22,
                              blurSigma: 10,
                              opacity: 0.78,
                              padding: const EdgeInsets.all(3),
                              child: Row(
                                children: [
                                  Expanded(
                                    child: _GlassModeTab(
                                      label: '单点模拟',
                                      icon: Icons.my_location_rounded,
                                      selected: !isRoute,
                                      onTap: () => widget.onModeChanged(SimMode.singlePoint),
                                    ),
                                  ),
                                  const SizedBox(width: 4),
                                  Expanded(
                                    child: _GlassModeTab(
                                      label: '路线模拟',
                                      icon: Icons.route_rounded,
                                      selected: isRoute,
                                      onTap: () => widget.onModeChanged(SimMode.route),
                                    ),
                                  ),
                                ],
                              ),
                            ),
                          ),
                          const SizedBox(width: 8),
                          GlassSurface(
                            borderRadius: 20,
                            enableBlur: false,
                            tintColor: widget.config.runMode == RunModeType.root
                                ? cs.tertiaryContainer
                                : cs.secondaryContainer,
                            opacity: 0.90,
                            padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 10),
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
                                    fontWeight: FontWeight.w800,
                                    color: widget.config.runMode == RunModeType.root
                                        ? cs.onTertiaryContainer
                                        : cs.onSecondaryContainer,
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ],
                      ),

                      if (!snap.isRunning)
                        GlassSurface(
                          margin: const EdgeInsets.only(top: 6),
                          borderRadius: 16,
                          enableBlur: false,
                          opacity: 0.86,
                          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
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
                                    ? '路线模式 · 点击地图添加途经点（已选 ${widget.routePoints.length} 个）'
                                    : '单点模式 · 点击地图或下方快捷地点设为模拟位置',
                                style: TextStyle(
                                  fontSize: 11.5,
                                  fontWeight: FontWeight.w600,
                                  color: cs.onSurface,
                                ),
                              ),
                            ],
                          ),
                        ),

                      if (snap.isRunning) _buildTelemetryCard(context, snap),
                    ],
                  ],
                ),
              ),
            ),
          ),

          // 3. Right Floating Glass Map Tools
          Positioned(
            right: 12,
            bottom: bottomNavClearance + (isRoute ? 182 : 162),
            child: Column(
              children: [
                GlassCircleButton(
                  icon: Icons.my_location_rounded,
                  tooltip: '定位当前位置',
                  active: false,
                  onTap: widget.onLocateMe,
                ),
                const SizedBox(height: 10),
                GlassCircleButton(
                  icon: _isSatellite ? Icons.map_rounded : Icons.satellite_alt_rounded,
                  tooltip: _isSatellite ? '普通地图' : '卫星地图',
                  active: _isSatellite,
                  onTap: () {
                    setState(() => _isSatellite = !_isSatellite);
                    StrideBridge.setSatellite(_isSatellite);
                  },
                ),
                const SizedBox(height: 10),
                GlassCircleButton(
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

          // 4. Bottom Frosted Glass Action Dock with Available Places/Routes + Inline Config
          Positioned(
            left: 12,
            right: 12,
            bottom: bottomNavClearance,
            child: GlassSurface(
              borderRadius: 24,
              blurSigma: 12,
              opacity: 0.84,
              padding: const EdgeInsets.fromLTRB(14, 12, 14, 10),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  // Top Header: Selected Target + Tune + Start/Stop
                  Row(
                    children: [
                      Container(
                        width: 38,
                        height: 38,
                        decoration: BoxDecoration(
                          color: isRoute ? cs.primaryContainer : cs.secondaryContainer,
                          borderRadius: BorderRadius.circular(13),
                        ),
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
                                  ? '里程 ${formatDistance(widget.routeDistanceMeters)} · ${widget.config.minSpeedMps.toStringAsFixed(1)}~${widget.config.maxSpeedMps.toStringAsFixed(1)} m/s'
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
                        tooltip: '修改速度与模拟参数',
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

                  const SizedBox(height: 8),

                  // Saved Routes / Places Selector Strip
                  if (isRoute)
                    _buildSavedRoutesStrip(context, cs)
                  else
                    _buildSavedPlacesStrip(context, cs),

                  const SizedBox(height: 6),

                  // Bottom Row: Quick Config Pills (Speed/Drift/Cadence) + Mode Actions
                  SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: Row(
                      children: [
                        if (isRoute) ...[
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
                          FilterChip(
                            avatar: Icon(
                              Icons.gesture_rounded,
                              size: 15,
                              color: widget.smoothCorners ? cs.onPrimary : cs.primary,
                            ),
                            label: Text(
                              '平滑拐角',
                              style: TextStyle(
                                fontSize: 11.5,
                                fontWeight: FontWeight.w600,
                                color: widget.smoothCorners ? cs.onPrimary : cs.onSurface,
                              ),
                            ),
                            selected: widget.smoothCorners,
                            showCheckmark: false,
                            selectedColor: cs.primary,
                            backgroundColor: cs.surface.withValues(alpha: 0.65),
                            side: BorderSide(color: cs.outlineVariant.withValues(alpha: 0.45)),
                            visualDensity: VisualDensity.compact,
                            onSelected: widget.onToggleSmoothCorners,
                          ),
                          const SizedBox(width: 6),
                          _QuickActionChip(
                            icon: switch (widget.config.loopMode) {
                              LoopModeType.once => Icons.looks_one_rounded,
                              LoopModeType.loop => Icons.repeat_rounded,
                              LoopModeType.pingPong => Icons.swap_horiz_rounded,
                            },
                            label: switch (widget.config.loopMode) {
                              LoopModeType.once => '单次',
                              LoopModeType.loop => '循环跑圈',
                              LoopModeType.pingPong => '往返',
                            },
                            tonal: widget.config.loopMode != LoopModeType.once,
                            onTap: () {
                              final next = switch (widget.config.loopMode) {
                                LoopModeType.once => LoopModeType.loop,
                                LoopModeType.loop => LoopModeType.pingPong,
                                LoopModeType.pingPong => LoopModeType.once,
                              };
                              widget.onConfigChanged(widget.config.copyWith(loopMode: next));
                            },
                          ),
                          const SizedBox(width: 6),
                          _QuickActionChip(
                            icon: Icons.bookmark_add_rounded,
                            label: '保存',
                            tonal: true,
                            onTap: widget.routePoints.length >= 2 ? _showSaveRouteDialog : null,
                          ),
                          const SizedBox(width: 6),
                        ] else ...[
                          _QuickActionChip(
                            icon: Icons.bookmark_add_rounded,
                            label: '收藏此点',
                            tonal: true,
                            onTap: _showSavePlaceDialog,
                          ),
                          const SizedBox(width: 6),
                        ],
                        // Quick editable speed & config summary chip
                        _QuickActionChip(
                          icon: Icons.speed_rounded,
                          label:
                              '${widget.config.minSpeedMps.toStringAsFixed(1)}~${widget.config.maxSpeedMps.toStringAsFixed(1)} m/s${widget.config.driftEnabled ? ' · ±${widget.config.maxDriftMeters.toStringAsFixed(1)}m' : ''}${widget.config.cadenceEnabled ? ' · ${widget.config.minCadenceSpm}步' : ''}',
                          onTap: _openParamsSheet,
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildSavedRoutesStrip(BuildContext context, ColorScheme cs) {
    if (widget.savedRoutes.isEmpty) {
      return InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: widget.onOpenLibrary,
        child: Container(
          width: double.infinity,
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
          decoration: BoxDecoration(
            color: cs.surfaceContainerHighest.withValues(alpha: 0.55),
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: cs.outlineVariant.withValues(alpha: 0.45)),
          ),
          child: Row(
            children: [
              Icon(Icons.add_road_rounded, size: 16, color: cs.primary),
              const SizedBox(width: 6),
              Expanded(
                child: Text(
                  '暂无可用路线 · 点击地图绘点保存，或点此前往路线库添加',
                  style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant, fontWeight: FontWeight.w500),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ),
              Icon(Icons.chevron_right_rounded, size: 16, color: cs.primary),
            ],
          ),
        ),
      );
    }

    return SizedBox(
      height: 34,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        itemCount: widget.savedRoutes.length + 1,
        separatorBuilder: (_, __) => const SizedBox(width: 6),
        itemBuilder: (_, idx) {
          if (idx == widget.savedRoutes.length) {
            return ActionChip(
              avatar: Icon(Icons.add_rounded, size: 15, color: cs.primary),
              label: const Text('管理路线', style: TextStyle(fontSize: 11.5)),
              visualDensity: VisualDensity.compact,
              onPressed: widget.onOpenLibrary,
            );
          }
          final r = widget.savedRoutes[idx];
          final active = widget.activeRouteId == r.id;
          return ChoiceChip(
            label: Text(
              '${r.name} · ${formatDistance(r.totalDistanceMeters)}',
              style: TextStyle(
                fontSize: 11.5,
                fontWeight: active ? FontWeight.w700 : FontWeight.w500,
              ),
            ),
            selected: active,
            showCheckmark: false,
            visualDensity: VisualDensity.compact,
            onSelected: (_) => widget.onLoadSavedRoute(r),
          );
        },
      ),
    );
  }

  Widget _buildSavedPlacesStrip(BuildContext context, ColorScheme cs) {
    if (widget.savedPlaces.isEmpty) {
      return InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: _showSavePlaceDialog,
        child: Container(
          width: double.infinity,
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
          decoration: BoxDecoration(
            color: cs.surfaceContainerHighest.withValues(alpha: 0.55),
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: cs.outlineVariant.withValues(alpha: 0.45)),
          ),
          child: Row(
            children: [
              Icon(Icons.add_location_alt_rounded, size: 16, color: cs.primary),
              const SizedBox(width: 6),
              Expanded(
                child: Text(
                  '暂无常用地点 · 点击收藏当前点或去路线库添加地点',
                  style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant, fontWeight: FontWeight.w500),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                ),
              ),
              Icon(Icons.chevron_right_rounded, size: 16, color: cs.primary),
            ],
          ),
        ),
      );
    }

    return SizedBox(
      height: 34,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        itemCount: widget.savedPlaces.length + 1,
        separatorBuilder: (_, __) => const SizedBox(width: 6),
        itemBuilder: (_, idx) {
          if (idx == widget.savedPlaces.length) {
            return ActionChip(
              avatar: Icon(Icons.add_rounded, size: 15, color: cs.primary),
              label: const Text('管理地点', style: TextStyle(fontSize: 11.5)),
              visualDensity: VisualDensity.compact,
              onPressed: widget.onOpenLibrary,
            );
          }
          final p = widget.savedPlaces[idx];
          final active = widget.activePlaceId == p.id;
          return ChoiceChip(
            avatar: Icon(Icons.place_rounded, size: 14, color: active ? cs.primary : cs.onSurfaceVariant),
            label: Text(
              p.name,
              style: TextStyle(
                fontSize: 11.5,
                fontWeight: active ? FontWeight.w700 : FontWeight.w500,
              ),
            ),
            selected: active,
            showCheckmark: false,
            visualDensity: VisualDensity.compact,
            onSelected: (_) => widget.onLoadSavedPlace(p),
          );
        },
      ),
    );
  }

  Widget _buildTelemetryCard(BuildContext context, SimSnapshot snap) {
    final pct = (snap.progress * 100).clamp(0, 100).toInt();

    return GlassSurface(
      margin: const EdgeInsets.only(top: 8),
      borderRadius: 18,
      blurSigma: 12,
      tintColor: const Color(0xFF0F172A),
      opacity: 0.82,
      padding: const EdgeInsets.fromLTRB(12, 10, 12, 8),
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
                  style: const TextStyle(
                    color: Colors.white,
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
          Wrap(
            spacing: 10,
            runSpacing: 4,
            children: [
              Text(
                '速度 ${snap.speedMps.toStringAsFixed(2)} m/s (${formatPace(snap.speedMps)})',
                style: TextStyle(color: Colors.white.withValues(alpha: 0.88), fontSize: 11.5),
              ),
              Text(
                '偏移 ${snap.driftMeters >= 0 ? '+' : ''}${snap.driftMeters.toStringAsFixed(1)}m',
                style: TextStyle(color: Colors.white.withValues(alpha: 0.88), fontSize: 11.5),
              ),
              if (snap.cadenceSpm > 0)
                Text(
                  '步频 ${snap.cadenceSpm} (${snap.totalSteps}步)',
                  style: const TextStyle(color: Colors.lightGreenAccent, fontSize: 11.5),
                ),
            ],
          ),
          if (snap.mode == SimMode.route &&
              snap.progress >= 0.999 &&
              widget.config.loopMode == LoopModeType.once)
            Container(
              margin: const EdgeInsets.only(top: 6),
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
              decoration: BoxDecoration(
                color: Colors.amber.withValues(alpha: 0.2),
                borderRadius: BorderRadius.circular(10),
                border: Border.all(color: Colors.amber.withValues(alpha: 0.55)),
              ),
              child: Row(
                children: [
                  const Icon(Icons.flag_rounded, size: 15, color: Colors.amberAccent),
                  const SizedBox(width: 6),
                  const Expanded(
                    child: Text(
                      '本圈已跑完 100%（单次模式停在终点）',
                      style: TextStyle(color: Colors.amberAccent, fontSize: 11.5, fontWeight: FontWeight.w600),
                    ),
                  ),
                  TextButton(
                    onPressed: () => widget.onConfigChanged(
                      widget.config.copyWith(loopMode: LoopModeType.loop),
                    ),
                    style: TextButton.styleFrom(
                      foregroundColor: Colors.amberAccent,
                      visualDensity: VisualDensity.compact,
                      padding: const EdgeInsets.symmetric(horizontal: 8),
                    ),
                    child: const Text('切为循环继续跑', style: TextStyle(fontSize: 11.5, fontWeight: FontWeight.w700)),
                  ),
                ],
              ),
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

class _GlassModeTab extends StatelessWidget {
  final String label;
  final IconData icon;
  final bool selected;
  final VoidCallback onTap;

  const _GlassModeTab({
    required this.label,
    required this.icon,
    required this.selected,
    required this.onTap,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return GestureDetector(
      onTap: onTap,
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 200),
        curve: Curves.easeOutCubic,
        padding: const EdgeInsets.symmetric(vertical: 8, horizontal: 10),
        decoration: BoxDecoration(
          color: selected ? cs.primary : Colors.transparent,
          borderRadius: BorderRadius.circular(18),
        ),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            Icon(
              icon,
              size: 16,
              color: selected ? cs.onPrimary : cs.onSurfaceVariant,
            ),
            const SizedBox(width: 5),
            Text(
              label,
              style: TextStyle(
                fontSize: 13,
                fontWeight: selected ? FontWeight.w800 : FontWeight.w600,
                color: selected ? cs.onPrimary : cs.onSurfaceVariant,
              ),
            ),
          ],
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
        size: 15,
        color: !enabled
            ? cs.onSurface.withValues(alpha: 0.35)
            : (tonal ? cs.onSecondaryContainer : cs.primary),
      ),
      label: Text(
        label,
        style: TextStyle(
          fontSize: 11.5,
          fontWeight: FontWeight.w600,
          color: !enabled
              ? cs.onSurface.withValues(alpha: 0.35)
              : (tonal ? cs.onSecondaryContainer : cs.onSurface),
        ),
      ),
      backgroundColor: tonal && enabled
          ? cs.secondaryContainer.withValues(alpha: 0.85)
          : cs.surface.withValues(alpha: 0.65),
      side: BorderSide(color: cs.outlineVariant.withValues(alpha: 0.45)),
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
    return GlassSurface(
      borderRadius: 28,
      blurSigma: 20,
      opacity: 0.90,
      child: DraggableScrollableSheet(
        expand: false,
        initialChildSize: 0.68,
        minChildSize: 0.45,
        maxChildSize: 0.9,
        builder: (_, scrollCtrl) => ListView(
          controller: scrollCtrl,
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 28),
          children: [
            Center(
              child: Container(
                width: 40,
                height: 4,
                margin: const EdgeInsets.only(bottom: 12),
                decoration: BoxDecoration(
                  color: cs.onSurfaceVariant.withValues(alpha: 0.4),
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ),
            Text(
              '模拟参数配置',
              style: Theme.of(context).textTheme.titleLarge?.copyWith(fontWeight: FontWeight.bold),
            ),
            const SizedBox(height: 12),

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
                              color: cs.errorContainer.withValues(alpha: 0.7),
                              borderRadius: BorderRadius.circular(10),
                            ),
                            child: Text(
                              '提示：当前未激活 LSPosed 模块或未切换 ROOT 模式，开启后请在「设置」页完成配置。',
                              style: TextStyle(fontSize: 11.5, color: cs.onErrorContainer),
                            ),
                          ),
                      ],
                    )
                  : const SizedBox.shrink(),
            ),
          ],
        ),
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
        color: cs.surfaceContainerLow.withValues(alpha: 0.78),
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
