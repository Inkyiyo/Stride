import 'dart:async';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';
import 'glass_widgets.dart';
import 'stride_glyphs.dart';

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

  Future<void> _onSearchSubmitted() async {
    final q = _searchCtrl.text.trim();
    if (q.isEmpty) return;

    final parts = q.split(RegExp(r'[,，\s]+')).where((e) => e.isNotEmpty).toList();
    if (parts.length == 2) {
      final lat = double.tryParse(parts[0]);
      final lng = double.tryParse(parts[1]);
      if (lat != null &&
          lng != null &&
          lat >= -90 &&
          lat <= 90 &&
          lng >= -180 &&
          lng <= 180) {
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
        showStrideBanner(
          context,
          '未找到匹配地点，请尝试输入城市+关键词',
          level: BannerLevel.warning,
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
      showStrideBanner(
        context,
        '请先在地图上添加至少 2 个途经点',
        level: BannerLevel.warning,
      );
      return;
    }
    final ctrl = TextEditingController(text: widget.routeName);
    final name = await showFloatingDialog<String>(
      context: context,
      child: AlertDialog(
        title: '保存模拟路线',
        hasFields: true,
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(),
            child: const Text('取消'),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(ctrl.text.trim()),
            child: const Text('保存'),
          ),
        ],
        child: TextField(
          controller: ctrl,
          autofocus: true,
          decoration: const InputDecoration(
            hintText: '路线名称（例如：第一田径场 5 公里）',
          ),
        ),
      ),
    );
    if (name != null && name.isNotEmpty) {
      await widget.onSaveRoute(name);
    }
  }

  Future<void> _showSavePlaceDialog() async {
    final defaultName =
        widget.singleAddress == '正在定位...' ? '收藏地点' : widget.singleAddress;
    final ctrl = TextEditingController(text: defaultName);
    final name = await showFloatingDialog<String>(
      context: context,
      child: AlertDialog(
        title: '收藏当前地点',
        hasFields: true,
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(),
            child: const Text('取消'),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(ctrl.text.trim()),
            child: const Text('收藏'),
          ),
        ],
        child: TextField(
          controller: ctrl,
          autofocus: true,
          decoration: const InputDecoration(
            hintText: '地点名称（例如：学校操场 / 公司打卡点）',
          ),
        ),
      ),
    );
    if (name != null && name.isNotEmpty) {
      await widget.onSaveCurrentPlace(name);
    }
  }

  void _openParamsSheet() {
    showSheet<void>(
      context: context,
      builder: (ctx) => _ParamsSheet(
        initialConfig: widget.config,
        rootStatus: widget.rootStatus,
        onChanged: widget.onConfigChanged,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;
    final snap = widget.snapshot;
    final isRoute = widget.currentMode == SimMode.route;
    // Place bottom dock tightly above NavigationDock with crisp breathing room.
    final bottomNavClearance = context.bottomInset + 8.0;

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

          // 2. Top Floating Liquid Glass Search Bar + Autocomplete + Mode Switcher + Telemetry HUD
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
                    PrismGlassPanel(
                      pill: true,
                      child: SearchField(
                        controller: _searchCtrl,
                        focusNode: _searchFocus,
                        fill: const Color(0x00000000),
                        hintText: '搜索地点、学校、公园或输入 纬度,经度',
                        onChanged: _onSearchTextChanged,
                        onSubmitted: _onSearchSubmitted,
                        trailing: _searching
                            ? const Padding(
                                padding: EdgeInsets.only(right: 12),
                                child: ActivityIndicator(size: 18),
                              )
                            : null,
                      ),
                    ),

                    if (_suggestions.isNotEmpty)
                      PrismGlassPanel(
                        margin: const EdgeInsets.only(top: 6),
                        cornerRadius: AppCorner.lg,
                        child: ConstrainedBox(
                          constraints: const BoxConstraints(maxHeight: 260),
                          child: ListView.separated(
                            padding: const EdgeInsets.symmetric(vertical: 4),
                            shrinkWrap: true,
                            itemCount: _suggestions.length,
                            separatorBuilder: (_, __) => const Divider(),
                            itemBuilder: (_, idx) {
                              final item = _suggestions[idx];
                              return PressRegion(
                                onTap: () => _pickSuggestion(item),
                                child: ListRow(
                                  padding: const EdgeInsets.symmetric(
                                    horizontal: 14,
                                    vertical: 8,
                                  ),
                                  leading: DecoratedBox(
                                    decoration: ShapeDecoration(
                                      color: cs.primaryContainer,
                                      shape: AppShape.circle,
                                    ),
                                    child: SizedBox.square(
                                      dimension: 32,
                                      child: Center(
                                        child: GlyphIcon(
                                          Glyphs.pin,
                                          size: 16,
                                          color: cs.onPrimaryContainer,
                                        ),
                                      ),
                                    ),
                                  ),
                                  title: Text(
                                    item.key,
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                  ),
                                  subtitle: item.subtitle.isNotEmpty
                                      ? Text(
                                          item.subtitle,
                                          maxLines: 1,
                                          overflow: TextOverflow.ellipsis,
                                        )
                                      : null,
                                  trailing: GlyphIcon(
                                    Glyphs.chevronForward,
                                    size: 16,
                                    color: cs.onSurfaceVariant,
                                  ),
                                ),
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
                            child: SegmentedControl<SimMode>(
                              segments: const [
                                (SimMode.singlePoint, '单点模拟'),
                                (SimMode.route, '路线模拟'),
                              ],
                              value: widget.currentMode,
                              onChanged: widget.onModeChanged,
                            ),
                          ),
                          const SizedBox(width: 8),
                          PrismGlassPanel(
                            pill: true,
                            tintColor: widget.config.runMode == RunModeType.root
                                ? cs.tertiaryContainer
                                : null,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 12,
                              vertical: 9,
                            ),
                            child: Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                GlyphIcon(
                                  widget.config.runMode == RunModeType.root
                                      ? StrideGlyphs.shield
                                      : StrideGlyphs.settings,
                                  size: 14,
                                  fill: 1,
                                  color: widget.config.runMode ==
                                          RunModeType.root
                                      ? cs.onTertiaryContainer
                                      : cs.primary,
                                ),
                                const SizedBox(width: 5),
                                Text(
                                  widget.config.runMode == RunModeType.root
                                      ? 'ROOT'
                                      : 'NOROOT',
                                  style: AppTextStyle.caption2
                                      .of(context, emphasized: true)
                                      .copyWith(
                                        color: widget.config.runMode ==
                                                RunModeType.root
                                            ? cs.onTertiaryContainer
                                            : cs.onSurface,
                                      ),
                                ),
                              ],
                            ),
                          ),
                        ],
                      ),

                      if (!snap.isRunning)
                        Align(
                          alignment: Alignment.center,
                          child: PrismGlassPanel(
                            margin: const EdgeInsets.only(top: 6),
                            pill: true,
                            padding: const EdgeInsets.symmetric(
                              horizontal: 12,
                              vertical: 5,
                            ),
                            child: Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                GlyphIcon(
                                  isRoute ? StrideGlyphs.route : Glyphs.pin,
                                  size: 14,
                                  color: cs.primary,
                                ),
                                const SizedBox(width: 6),
                                Flexible(
                                  child: Text(
                                    isRoute
                                        ? '路线模式 · 点击地图添加途经点（已选 ${widget.routePoints.length} 个）'
                                        : '单点模式 · 点击地图或下方快捷地点设为模拟位置',
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: AppTextStyle.caption1
                                        .of(context, emphasized: true)
                                        .copyWith(color: cs.onSurface),
                                  ),
                                ),
                              ],
                            ),
                          ),
                        ),

                      if (snap.isRunning) _buildTelemetryCard(context, snap),
                    ],
                  ],
                ),
              ),
            ),
          ),

          // 3. Right Floating Liquid Glass Map Tools
          Positioned(
            right: 12,
            bottom: bottomNavClearance + (isRoute ? 186 : 166),
            child: Column(
              children: [
                PrismGlassCircleButton(
                  glyph: StrideGlyphs.locate,
                  tooltip: '定位当前位置',
                  active: false,
                  onTap: widget.onLocateMe,
                ),
                const SizedBox(height: 10),
                PrismGlassCircleButton(
                  glyph: StrideGlyphs.layers,
                  tooltip: _isSatellite ? '普通地图' : '卫星地图',
                  active: _isSatellite,
                  onTap: () {
                    setState(() => _isSatellite = !_isSatellite);
                    StrideBridge.setSatellite(_isSatellite);
                  },
                ),
                const SizedBox(height: 10),
                PrismGlassCircleButton(
                  glyph: StrideGlyphs.joystick,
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

          // 4. Bottom Liquid Glass Control Dock
          Positioned(
            left: 12,
            right: 12,
            bottom: bottomNavClearance,
            child: PrismGlassPanel(
              cornerRadius: AppCorner.listGroup,
              padding: const EdgeInsets.fromLTRB(14, 12, 14, 10),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      DecoratedBox(
                        decoration: ShapeDecoration(
                          color: isRoute
                              ? cs.primaryContainer
                              : cs.secondaryContainer,
                          shape: AppShape.md,
                        ),
                        child: SizedBox.square(
                          dimension: 38,
                          child: Center(
                            child: GlyphIcon(
                              isRoute ? StrideGlyphs.route : Glyphs.pin,
                              size: 19,
                              color: isRoute
                                  ? cs.onPrimaryContainer
                                  : cs.onSecondaryContainer,
                            ),
                          ),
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
                              style: AppTextStyle.subheadline
                                  .of(context, emphasized: true),
                            ),
                            const SizedBox(height: 2),
                            Text(
                              isRoute
                                  ? '里程 ${formatDistance(widget.routeDistanceMeters)} · ${widget.config.minSpeedMps.toStringAsFixed(1)}~${widget.config.maxSpeedMps.toStringAsFixed(1)} m/s'
                                  : 'WGS84: ${widget.singleWgsPoint.lat.toStringAsFixed(5)}, ${widget.singleWgsPoint.lng.toStringAsFixed(5)}',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: AppTextStyle.caption1
                                  .of(context)
                                  .copyWith(color: cs.onSurfaceVariant),
                            ),
                          ],
                        ),
                      ),
                      const SizedBox(width: 6),
                      IconButton(
                        tooltip: '修改速度与模拟参数',
                        onPressed: _openParamsSheet,
                        style: ButtonStyle.from(
                          backgroundColor: cs.secondaryContainer,
                          foregroundColor: cs.onSecondaryContainer,
                        ),
                        icon: GlyphIcon(
                          StrideGlyphs.settings,
                          size: 19,
                          color: cs.onSecondaryContainer,
                        ),
                      ),
                      const SizedBox(width: 6),
                      FilledButton.icon(
                        onPressed: widget.onStartStop,
                        style: ButtonStyle.from(
                          backgroundColor:
                              snap.isRunning ? cs.destructive : cs.primary,
                          foregroundColor:
                              snap.isRunning ? cs.onError : cs.onPrimary,
                          padding: const EdgeInsets.symmetric(
                            horizontal: 14,
                            vertical: 9,
                          ),
                        ),
                        icon: GlyphIcon(
                          snap.isRunning
                              ? StrideGlyphs.stop
                              : StrideGlyphs.play,
                          size: 16,
                          fill: 1,
                          color: snap.isRunning ? cs.onError : cs.onPrimary,
                        ),
                        label: Text(snap.isRunning ? '停止' : '开始'),
                      ),
                    ],
                  ),

                  const SizedBox(height: 8),

                  if (isRoute)
                    _buildSavedRoutesStrip(context, cs)
                  else
                    _buildSavedPlacesStrip(context, cs),

                  const SizedBox(height: 8),

                  SingleChildScrollView(
                    scrollDirection: Axis.horizontal,
                    child: Row(
                      children: [
                        if (isRoute) ...[
                          PrismPillButton(
                            glyph: StrideGlyphs.undo,
                            label: '撤销',
                            enabled: widget.routePoints.isNotEmpty,
                            onTap: widget.onUndoPoint,
                          ),
                          const SizedBox(width: 6),
                          PrismPillButton(
                            glyph: StrideGlyphs.trash,
                            label: '清空',
                            enabled: widget.routePoints.isNotEmpty,
                            onTap: widget.onClearRoute,
                          ),
                          const SizedBox(width: 6),
                          PrismPillButton(
                            glyph: StrideGlyphs.wave,
                            label: '平滑拐角',
                            selected: widget.smoothCorners,
                            onTap: () => widget
                                .onToggleSmoothCorners(!widget.smoothCorners),
                          ),
                          const SizedBox(width: 6),
                          PrismPillButton(
                            glyph: StrideGlyphs.repeat,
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
                              widget.onConfigChanged(
                                widget.config.copyWith(loopMode: next),
                              );
                            },
                          ),
                          const SizedBox(width: 6),
                          PrismPillButton(
                            glyph: StrideGlyphs.bookmark,
                            label: '保存',
                            tonal: true,
                            enabled: widget.routePoints.length >= 2,
                            onTap: _showSaveRouteDialog,
                          ),
                          const SizedBox(width: 6),
                        ] else ...[
                          PrismPillButton(
                            glyph: StrideGlyphs.bookmark,
                            label: '收藏此点',
                            tonal: true,
                            onTap: _showSavePlaceDialog,
                          ),
                          const SizedBox(width: 6),
                        ],
                        PrismPillButton(
                          glyph: StrideGlyphs.speed,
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
      return PressRegion(
        onTap: widget.onOpenLibrary,
        child: DecoratedBox(
          decoration: ShapeDecoration(
            color: cs.surfaceContainerHighest.withValues(alpha: 0.60),
            shape: AppShape.sm,
          ),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
            child: Row(
              children: [
                GlyphIcon(StrideGlyphs.route, size: 15, color: cs.primary),
                const SizedBox(width: 6),
                Expanded(
                  child: Text(
                    '暂无可用路线 · 点击地图绘点保存，或点此前往路线库添加',
                    style: AppTextStyle.caption1
                        .of(context)
                        .copyWith(color: cs.onSurfaceVariant),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
                GlyphIcon(Glyphs.chevronForward, size: 15, color: cs.primary),
              ],
            ),
          ),
        ),
      );
    }

    return SizedBox(
      height: 32,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        itemCount: widget.savedRoutes.length + 1,
        separatorBuilder: (_, __) => const SizedBox(width: 6),
        itemBuilder: (_, idx) {
          if (idx == widget.savedRoutes.length) {
            return PrismPillButton(
              glyph: StrideGlyphs.add,
              label: '管理路线',
              onTap: widget.onOpenLibrary,
            );
          }
          final r = widget.savedRoutes[idx];
          final active = widget.activeRouteId == r.id;
          return PrismPillButton(
            label: '${r.name} · ${formatDistance(r.totalDistanceMeters)}',
            selected: active,
            onTap: () => widget.onLoadSavedRoute(r),
          );
        },
      ),
    );
  }

  Widget _buildSavedPlacesStrip(BuildContext context, ColorScheme cs) {
    if (widget.savedPlaces.isEmpty) {
      return PressRegion(
        onTap: _showSavePlaceDialog,
        child: DecoratedBox(
          decoration: ShapeDecoration(
            color: cs.surfaceContainerHighest.withValues(alpha: 0.60),
            shape: AppShape.sm,
          ),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
            child: Row(
              children: [
                GlyphIcon(Glyphs.pin, size: 15, color: cs.primary),
                const SizedBox(width: 6),
                Expanded(
                  child: Text(
                    '暂无常用地点 · 点击收藏当前点或去路线库添加地点',
                    style: AppTextStyle.caption1
                        .of(context)
                        .copyWith(color: cs.onSurfaceVariant),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
                GlyphIcon(Glyphs.chevronForward, size: 15, color: cs.primary),
              ],
            ),
          ),
        ),
      );
    }

    return SizedBox(
      height: 32,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        itemCount: widget.savedPlaces.length + 1,
        separatorBuilder: (_, __) => const SizedBox(width: 6),
        itemBuilder: (_, idx) {
          if (idx == widget.savedPlaces.length) {
            return PrismPillButton(
              glyph: StrideGlyphs.add,
              label: '管理地点',
              onTap: widget.onOpenLibrary,
            );
          }
          final p = widget.savedPlaces[idx];
          final active = widget.activePlaceId == p.id;
          return PrismPillButton(
            glyph: Glyphs.pin,
            label: p.name,
            selected: active,
            onTap: () => widget.onLoadSavedPlace(p),
          );
        },
      ),
    );
  }

  Widget _buildTelemetryCard(BuildContext context, SimSnapshot snap) {
    final pct = (snap.progress * 100).clamp(0, 100).toInt();

    return PrismGlassPanel(
      margin: const EdgeInsets.only(top: 8),
      cornerRadius: AppCorner.lg,
      darkTint: true,
      padding: const EdgeInsets.fromLTRB(12, 10, 12, 8),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Row(
            children: [
              DecoratedBox(
                decoration: ShapeDecoration(
                  color: snap.isPaused
                      ? const Color(0xFFFBBF24)
                      : const Color(0xFF4ADE80),
                  shape: AppShape.circle,
                ),
                child: const SizedBox.square(dimension: 8),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  snap.mode == SimMode.route
                      ? '${snap.routeName} · $pct% (${formatDistance(snap.distanceTraveledMeters)}/${formatDistance(snap.totalDistanceMeters)})'
                      : '单点模拟运行中',
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: AppTextStyle.caption1
                      .of(context, emphasized: true)
                      .copyWith(color: const Color(0xFFFFFFFF)),
                ),
              ),
              PressRegion(
                onTap: () => StrideBridge.togglePause(),
                child: DecoratedBox(
                  decoration: ShapeDecoration(
                    color: const Color(0xFFFFFFFF).withValues(alpha: 0.18),
                    shape: AppShape.full,
                  ),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 11,
                      vertical: 5,
                    ),
                    child: Text(
                      snap.isPaused ? '继续' : '暂停',
                      style: AppTextStyle.caption2
                          .of(context, emphasized: true)
                          .copyWith(color: const Color(0xFFFFFFFF)),
                    ),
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
                style: AppTextStyle.caption2
                    .of(context)
                    .copyWith(color: const Color(0xE0FFFFFF)),
              ),
              Text(
                '偏移 ${snap.driftMeters >= 0 ? '+' : ''}${snap.driftMeters.toStringAsFixed(1)}m',
                style: AppTextStyle.caption2
                    .of(context)
                    .copyWith(color: const Color(0xE0FFFFFF)),
              ),
              if (snap.cadenceSpm > 0)
                Text(
                  '步频 ${snap.cadenceSpm} (${snap.totalSteps}步)',
                  style: AppTextStyle.caption2
                      .of(context, emphasized: true)
                      .copyWith(color: const Color(0xFF86EFAC)),
                ),
            ],
          ),
          if (snap.mode == SimMode.route &&
              snap.progress >= 0.999 &&
              widget.config.loopMode == LoopModeType.once)
            Padding(
              padding: const EdgeInsets.only(top: 6),
              child: DecoratedBox(
                decoration: ShapeDecoration(
                  color: const Color(0x33F59E0B),
                  shape: RoundedSuperellipseBorder(
                    borderRadius: AppRadius.sm,
                    side: const BorderSide(color: Color(0x8CFBBF24)),
                  ),
                ),
                child: Padding(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                  child: Row(
                    children: [
                      const Expanded(
                        child: Text(
                          '本圈已跑完 100%（单次模式停在终点）',
                          style: TextStyle(
                            color: Color(0xFFFDE68A),
                            fontSize: 11.5,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                      ),
                      PressRegion(
                        onTap: () => widget.onConfigChanged(
                          widget.config.copyWith(loopMode: LoopModeType.loop),
                        ),
                        child: const Padding(
                          padding:
                              EdgeInsets.symmetric(horizontal: 6, vertical: 2),
                          child: Text(
                            '切为循环继续跑',
                            style: TextStyle(
                              color: Color(0xFFFBBF24),
                              fontSize: 11.5,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          if (snap.mode == SimMode.route)
            Padding(
              padding: const EdgeInsets.only(top: 4),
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

class _ParamsSheet extends StatefulWidget {
  final SimConfig initialConfig;
  final RootStatus rootStatus;
  final ValueChanged<SimConfig> onChanged;

  const _ParamsSheet({
    required this.initialConfig,
    required this.rootStatus,
    required this.onChanged,
  });

  @override
  State<_ParamsSheet> createState() => _ParamsSheetState();
}

class _ParamsSheetState extends State<_ParamsSheet> {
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
    final cs = context.colorScheme;

    return PrismScaffold(
      bar: ScaffoldBar(
        isCompact: true,
        listenable: Listenable.merge(const []),
        loading: ValueNotifier<bool>(false),
        builder: (ctx) => SheetToolBar(
          appBar: AppBar(
            title: const Text('模拟参数配置'),
            actions: [
              AppBarActionButton(
                data: IconButtonData(
                  glyph: Glyphs.close,
                  tooltip: '关闭',
                  onPressed: () => Navigator.of(ctx).pop(),
                ),
              ),
            ],
          ),
        ),
      ),
      body: SectionsView(
        children: [
          generateSection(
            title:
                '速度范围浮动（${_cfg.minSpeedMps.toStringAsFixed(1)} ~ ${_cfg.maxSpeedMps.toStringAsFixed(1)} m/s · ${formatPace(_cfg.maxSpeedMps)} ~ ${formatPace(_cfg.minSpeedMps)}）',
            items: [
              Card(
                inert: true,
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Text('最低速度', style: context.listTitleStyle),
                        Text(
                          '${_cfg.minSpeedMps.toStringAsFixed(1)} m/s',
                          style: context.listValueStyle,
                        ),
                      ],
                    ),
                    Slider(
                      min: 0.4,
                      max: 20.0,
                      divisions: 98,
                      value: _cfg.minSpeedMps.clamp(0.4, 20.0),
                      onChanged: (v) {
                        final maxV =
                            v > _cfg.maxSpeedMps ? v : _cfg.maxSpeedMps;
                        _update(
                          _cfg.copyWith(minSpeedMps: v, maxSpeedMps: maxV),
                        );
                      },
                    ),
                    const SizedBox(height: 6),
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Text('最高速度', style: context.listTitleStyle),
                        Text(
                          '${_cfg.maxSpeedMps.toStringAsFixed(1)} m/s',
                          style: context.listValueStyle,
                        ),
                      ],
                    ),
                    Slider(
                      min: 0.4,
                      max: 20.0,
                      divisions: 98,
                      value: _cfg.maxSpeedMps.clamp(0.4, 20.0),
                      onChanged: (v) {
                        final minV =
                            v < _cfg.minSpeedMps ? v : _cfg.minSpeedMps;
                        _update(
                          _cfg.copyWith(minSpeedMps: minV, maxSpeedMps: v),
                        );
                      },
                    ),
                    const SizedBox(height: 10),
                    Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      children: [
                        _presetChip('步行', 1.0, 1.6),
                        _presetChip('慢跑', 2.4, 3.4),
                        _presetChip('快跑', 3.6, 4.8),
                        _presetChip('骑行', 5.0, 7.6),
                        _presetChip('驾车', 11.0, 16.0),
                      ],
                    ),
                  ],
                ),
              ),
            ],
          ),
          generateSection(
            title: '路线随机小幅偏移',
            items: [
              Card(
                inert: true,
                child: ListRow(
                  leading: GlyphIcon(StrideGlyphs.wave, color: cs.primary),
                  title: const Text('开启平滑摆动偏移'),
                  subtitle: Text(
                    _cfg.driftEnabled
                        ? '在原路线两侧 ±${_cfg.maxDriftMeters.toStringAsFixed(1)} 米内平滑摆动'
                        : '已关闭（严格沿原路线移动）',
                  ),
                  trailing: Switch(
                    value: _cfg.driftEnabled,
                    onChanged: (v) => _update(_cfg.copyWith(driftEnabled: v)),
                  ),
                ),
              ),
              if (_cfg.driftEnabled)
                Card(
                  inert: true,
                  padding: const EdgeInsets.fromLTRB(16, 10, 16, 12),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text('最大偏移半径', style: context.listTitleStyle),
                          Text(
                            '±${_cfg.maxDriftMeters.toStringAsFixed(1)} m',
                            style: context.listValueStyle,
                          ),
                        ],
                      ),
                      Slider(
                        min: 0.5,
                        max: 15.0,
                        divisions: 29,
                        value: _cfg.maxDriftMeters.clamp(0.5, 15.0),
                        onChanged: (v) =>
                            _update(_cfg.copyWith(maxDriftMeters: v)),
                      ),
                    ],
                  ),
                ),
            ],
          ),
          generateSection(
            title: '路线循环方式',
            items: [
              Card(
                inert: true,
                padding: const EdgeInsets.all(14),
                child: SegmentedControl<LoopModeType>(
                  segments: const [
                    (LoopModeType.once, '单次'),
                    (LoopModeType.loop, '循环'),
                    (LoopModeType.pingPong, '往返'),
                  ],
                  value: _cfg.loopMode,
                  onChanged: (m) => _update(_cfg.copyWith(loopMode: m)),
                ),
              ),
            ],
          ),
          generateSection(
            title: '模拟步频（ROOT / LSPosed 模式）',
            items: [
              Card(
                inert: true,
                child: ListRow(
                  leading: GlyphIcon(StrideGlyphs.run, color: cs.primary),
                  title: const Text('步频传感器注入'),
                  subtitle: Text(
                    _cfg.cadenceEnabled
                        ? '${_cfg.minCadenceSpm} ~ ${_cfg.maxCadenceSpm} 步/分'
                        : (_cfg.runMode == RunModeType.root
                            ? '已关闭'
                            : '需在设置中开启 ROOT / LSPosed 模式'),
                  ),
                  trailing: Switch(
                    value: _cfg.cadenceEnabled,
                    onChanged: (v) => _update(_cfg.copyWith(cadenceEnabled: v)),
                  ),
                ),
              ),
              if (_cfg.cadenceEnabled)
                Card(
                  inert: true,
                  padding: const EdgeInsets.fromLTRB(16, 12, 16, 14),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text('最低步频', style: context.listTitleStyle),
                          Text(
                            '${_cfg.minCadenceSpm} 步/分',
                            style: context.listValueStyle,
                          ),
                        ],
                      ),
                      Slider(
                        min: 80,
                        max: 220,
                        divisions: 28,
                        value: _cfg.minCadenceSpm.toDouble().clamp(80, 220),
                        onChanged: (v) {
                          final minS = v.round();
                          final maxS = minS > _cfg.maxCadenceSpm
                              ? minS
                              : _cfg.maxCadenceSpm;
                          _update(
                            _cfg.copyWith(
                              minCadenceSpm: minS,
                              maxCadenceSpm: maxS,
                            ),
                          );
                        },
                      ),
                      const SizedBox(height: 6),
                      Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Text('最高步频', style: context.listTitleStyle),
                          Text(
                            '${_cfg.maxCadenceSpm} 步/分',
                            style: context.listValueStyle,
                          ),
                        ],
                      ),
                      Slider(
                        min: 80,
                        max: 220,
                        divisions: 28,
                        value: _cfg.maxCadenceSpm.toDouble().clamp(80, 220),
                        onChanged: (v) {
                          final maxS = v.round();
                          final minS = maxS < _cfg.minCadenceSpm
                              ? maxS
                              : _cfg.minCadenceSpm;
                          _update(
                            _cfg.copyWith(
                              minCadenceSpm: minS,
                              maxCadenceSpm: maxS,
                            ),
                          );
                        },
                      ),
                      if (_cfg.runMode != RunModeType.root ||
                          !widget.rootStatus.xposedActive) ...[
                        const SizedBox(height: 8),
                        DecoratedBox(
                          decoration: ShapeDecoration(
                            color: cs.errorContainer.withValues(alpha: 0.72),
                            shape: AppShape.sm,
                          ),
                          child: Padding(
                            padding: const EdgeInsets.all(10),
                            child: Text(
                              '提示：当前未激活 LSPosed 模块或未切换 ROOT 模式，开启后请在「设置」页完成配置。',
                              style: AppTextStyle.caption1
                                  .of(context)
                                  .copyWith(color: cs.onErrorContainer),
                            ),
                          ),
                        ),
                      ],
                    ],
                  ),
                ),
            ],
            last: true,
          ),
        ],
      ),
    );
  }

  Widget _presetChip(String label, double minV, double maxV) {
    final selected = (_cfg.minSpeedMps - minV).abs() < 0.05 &&
        (_cfg.maxSpeedMps - maxV).abs() < 0.05;
    return Chip(
      label: label,
      selected: selected,
      onPressed: () =>
          _update(_cfg.copyWith(minSpeedMps: minV, maxSpeedMps: maxV)),
    );
  }
}
