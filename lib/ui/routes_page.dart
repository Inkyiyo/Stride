import 'dart:async';
import 'package:flutter/widgets.dart';
import 'package:prism_ui/prism_ui.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';
import 'glass_widgets.dart';
import 'stride_glyphs.dart';

class RoutesPage extends StatefulWidget {
  final List<SavedRouteItem> routes;
  final List<SavedPlaceItem> places;
  final VoidCallback onRefresh;
  final ValueChanged<SavedRouteItem> onReplayRoute;
  final ValueChanged<SavedPlaceItem> onSelectPlace;
  final VoidCallback onCreateRouteOnMap;
  final VoidCallback onPickPlaceOnMap;

  const RoutesPage({
    super.key,
    required this.routes,
    required this.places,
    required this.onRefresh,
    required this.onReplayRoute,
    required this.onSelectPlace,
    required this.onCreateRouteOnMap,
    required this.onPickPlaceOnMap,
  });

  @override
  State<RoutesPage> createState() => _RoutesPageState();
}

class _RoutesPageState extends State<RoutesPage> {
  int _segment = 0; // 0 = routes, 1 = places
  final ValueNotifier<int> _segmentNotifier = ValueNotifier<int>(0);
  final ValueNotifier<bool> _loading = ValueNotifier<bool>(false);

  @override
  void dispose() {
    _segmentNotifier.dispose();
    _loading.dispose();
    super.dispose();
  }

  void _setSegment(int v) {
    setState(() => _segment = v);
    _segmentNotifier.value = v;
  }

  Future<void> _showAddPlaceDialog() async {
    final nameCtrl = TextEditingController();
    final searchCtrl = TextEditingController();
    final latCtrl = TextEditingController();
    final lngCtrl = TextEditingController();
    List<PlaceSuggestion> suggestions = [];
    Timer? debounce;

    final saved = await showFloatingDialog<bool>(
      context: context,
      child: StatefulBuilder(
        builder: (ctx, setDialogState) {
          final cs = ctx.colorScheme;
          return AlertDialog(
            title: '添加收藏地点',
            hasFields: true,
            actions: [
              TextButton(
                onPressed: () {
                  Navigator.of(ctx).pop(false);
                  widget.onPickPlaceOnMap();
                },
                child: const Text('去地图选点'),
              ),
              TextButton(
                onPressed: () => Navigator.of(ctx).pop(false),
                child: const Text('取消'),
              ),
              TextButton(
                onPressed: () async {
                  final lat = double.tryParse(latCtrl.text.trim());
                  final lng = double.tryParse(lngCtrl.text.trim());
                  final name = nameCtrl.text.trim();
                  if (name.isEmpty || lat == null || lng == null) {
                    showStrideBanner(
                      context,
                      '请填写名称并选择或输入有效经纬度',
                      level: BannerLevel.warning,
                    );
                    return;
                  }
                  await StrideBridge.savePlace(
                    name: name,
                    address: searchCtrl.text.trim().isNotEmpty
                        ? searchCtrl.text.trim()
                        : name,
                    lat: lat,
                    lng: lng,
                  );
                  if (ctx.mounted) Navigator.of(ctx).pop(true);
                },
                child: const Text('保存'),
              ),
            ],
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                SearchField(
                  controller: searchCtrl,
                  hintText: '搜索地点（自动填充坐标）',
                  onChanged: (v) {
                    debounce?.cancel();
                    if (v.trim().isEmpty) {
                      setDialogState(() => suggestions = []);
                      return;
                    }
                    debounce = Timer(const Duration(milliseconds: 280), () async {
                      final res = await StrideBridge.searchSuggestions(v.trim());
                      if (ctx.mounted) {
                        setDialogState(
                          () => suggestions = res.take(5).toList(),
                        );
                      }
                    });
                  },
                ),
                if (suggestions.isNotEmpty) ...[
                  const SizedBox(height: 8),
                  DecoratedBox(
                    decoration: ShapeDecoration(
                      color: SurfaceLevel.block.colorOf(cs),
                      shape: AppShape.md,
                    ),
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(maxHeight: 150),
                      child: ListView.separated(
                        padding: const EdgeInsets.symmetric(vertical: 4),
                        shrinkWrap: true,
                        itemCount: suggestions.length,
                        separatorBuilder: (_, __) => const Divider(),
                        itemBuilder: (_, idx) {
                          final s = suggestions[idx];
                          return PressRegion(
                            onTap: () {
                              nameCtrl.text = s.key;
                              latCtrl.text = s.lat.toStringAsFixed(6);
                              lngCtrl.text = s.lng.toStringAsFixed(6);
                              setDialogState(() => suggestions = []);
                            },
                            child: ListRow(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 12,
                                vertical: 8,
                              ),
                              title: Text(
                                s.key,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                              ),
                              subtitle: s.subtitle.isNotEmpty
                                  ? Text(
                                      s.subtitle,
                                      maxLines: 1,
                                      overflow: TextOverflow.ellipsis,
                                    )
                                  : null,
                            ),
                          );
                        },
                      ),
                    ),
                  ),
                ],
                const SizedBox(height: 10),
                TextField(
                  controller: nameCtrl,
                  decoration: const InputDecoration(
                    hintText: '地点名称（如：学校操场 / 公司）',
                  ),
                ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(
                      child: TextField(
                        controller: latCtrl,
                        keyboardType: const TextInputType.numberWithOptions(
                          decimal: true,
                          signed: true,
                        ),
                        decoration: const InputDecoration(
                          hintText: '纬度 BD09',
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: TextField(
                        controller: lngCtrl,
                        keyboardType: const TextInputType.numberWithOptions(
                          decimal: true,
                          signed: true,
                        ),
                        decoration: const InputDecoration(
                          hintText: '经度 BD09',
                        ),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          );
        },
      ),
    );
    debounce?.cancel();
    if (saved == true) {
      widget.onRefresh();
      if (mounted) {
        showStrideBanner(context, '已添加收藏地点', level: BannerLevel.success);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final cs = context.colorScheme;

    return PrismScaffold(
      bar: ScaffoldBar(
        isCompact: false,
        listenable: _segmentNotifier,
        loading: _loading,
        builder: (ctx) => AppBar(
          title: const Text('路线与地点库'),
          actions: [
            if (_segment == 0) ...[
              AppBarActionButton(
                data: IconButtonData(
                  glyph: StrideGlyphs.upload,
                  tooltip: '导入 GPX',
                  onPressed: () async {
                    final ok = await StrideBridge.importGpx();
                    if (!context.mounted) return;
                    if (ok) {
                      widget.onRefresh();
                      showStrideBanner(
                        context,
                        '已成功导入 GPX 路线',
                        level: BannerLevel.success,
                      );
                    }
                  },
                ),
              ),
              AppBarActionButton(
                data: IconButtonData(
                  glyph: StrideGlyphs.add,
                  tooltip: '地图添加路线',
                  onPressed: widget.onCreateRouteOnMap,
                ),
              ),
            ] else
              AppBarActionButton(
                data: IconButtonData(
                  glyph: StrideGlyphs.add,
                  tooltip: '添加地点',
                  onPressed: _showAddPlaceDialog,
                ),
              ),
          ],
        ),
      ),
      body: SectionsView(
        children: [
          SegmentedControl<int>(
            segments: [
              (0, '路线 (${widget.routes.length})'),
              (1, '地点 (${widget.places.length})'),
            ],
            value: _segment,
            onChanged: _setSegment,
          ),
          const SizedBox(height: 12),
          if (_segment == 0)
            ..._buildRoutesContent(context, cs)
          else
            ..._buildPlacesContent(context, cs),
        ],
      ),
    );
  }

  List<Widget> _buildRoutesContent(BuildContext context, ColorScheme cs) {
    if (widget.routes.isEmpty) {
      return [
        Card(
          inert: true,
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 36),
          child: Column(
            children: [
              DecoratedBox(
                decoration: ShapeDecoration(
                  color: cs.primaryContainer,
                  shape: AppShape.xl,
                ),
                child: SizedBox.square(
                  dimension: 64,
                  child: Center(
                    child: GlyphIcon(
                      StrideGlyphs.route,
                      size: 32,
                      color: cs.onPrimaryContainer,
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 16),
              Text(
                '暂无已保存的路线',
                style: AppTextStyle.headline.of(context),
              ),
              const SizedBox(height: 6),
              Text(
                '在地图绘制路线保存，或点右上角导入标准 GPX 轨迹后，主页即可一键选用与回放。',
                textAlign: TextAlign.center,
                style: AppTextStyle.footnote
                    .of(context)
                    .copyWith(color: cs.onSurfaceVariant, height: 1.5),
              ),
              const SizedBox(height: 18),
              FilledButton.icon(
                onPressed: widget.onCreateRouteOnMap,
                icon: GlyphIcon(StrideGlyphs.add, size: 17, color: cs.onPrimary),
                label: const Text('前往地图添加路线'),
              ),
            ],
          ),
        ),
      ];
    }

    return [
      generateSection(
        title: '已保存路线',
        items: widget.routes.map((r) {
          return Card(
            inert: true,
            padding: const EdgeInsets.all(14),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    DecoratedBox(
                      decoration: ShapeDecoration(
                        color: cs.primaryContainer,
                        shape: AppShape.md,
                      ),
                      child: SizedBox.square(
                        dimension: 40,
                        child: Center(
                          child: GlyphIcon(
                            StrideGlyphs.route,
                            size: 20,
                            color: cs.onPrimaryContainer,
                          ),
                        ),
                      ),
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            r.name,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: AppTextStyle.headline.of(context),
                          ),
                          const SizedBox(height: 2),
                          Text(
                            '${formatDistance(r.totalDistanceMeters)} · ${r.points.length} 个轨迹点',
                            style: AppTextStyle.footnote
                                .of(context)
                                .copyWith(color: cs.onSurfaceVariant),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(width: 8),
                    FilledButton.icon(
                      onPressed: () => widget.onReplayRoute(r),
                      icon: GlyphIcon(
                        StrideGlyphs.play,
                        size: 15,
                        fill: 1,
                        color: cs.onPrimary,
                      ),
                      label: const Text('回放'),
                    ),
                  ],
                ),
                const SizedBox(height: 10),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    PrismBadge(
                      text:
                          '${r.minSpeedMps.toStringAsFixed(1)}~${r.maxSpeedMps.toStringAsFixed(1)} m/s',
                      color: cs.primary,
                    ),
                    PrismBadge(
                      text: r.driftEnabled
                          ? '偏移 ±${r.maxDriftMeters.toStringAsFixed(1)}m'
                          : '无偏移',
                      color: cs.secondary,
                    ),
                    PrismBadge(
                      text: switch (r.loopMode) {
                        LoopModeType.once => '单次',
                        LoopModeType.loop => '循环跑圈',
                        LoopModeType.pingPong => '往返',
                      },
                      color: cs.tertiary,
                    ),
                    if (r.cadenceEnabled)
                      PrismBadge(
                        text: '步频 ${r.minCadenceSpm}~${r.maxCadenceSpm}',
                        color: cs.success,
                      ),
                  ],
                ),
                const SizedBox(height: 8),
                Row(
                  mainAxisAlignment: MainAxisAlignment.end,
                  children: [
                    TextButton.icon(
                      onPressed: () async {
                        final ok = await StrideBridge.exportGpx(r.id, r.name);
                        if (!context.mounted) return;
                        if (ok) {
                          showStrideBanner(
                            context,
                            'GPX 轨迹已导出',
                            level: BannerLevel.success,
                          );
                        }
                      },
                      icon: GlyphIcon(
                        StrideGlyphs.download,
                        size: 16,
                        color: cs.primary,
                      ),
                      label: const Text('导出 GPX'),
                    ),
                    const SizedBox(width: 4),
                    TextButton.icon(
                      onPressed: () async {
                        final confirm = await showFloatingDialog<bool>(
                          context: context,
                          child: AlertDialog(
                            title: '删除路线',
                            destructive: true,
                            actions: [
                              TextButton(
                                onPressed: () => Navigator.of(context).pop(false),
                                child: const Text('取消'),
                              ),
                              TextButton(
                                onPressed: () => Navigator.of(context).pop(true),
                                child: const Text('删除'),
                              ),
                            ],
                            child: Text(
                              '确定删除「${r.name}」吗？',
                              style: AppTextStyle.subheadline.of(context),
                            ),
                          ),
                        );
                        if (confirm == true) {
                          await StrideBridge.deleteRoute(r.id);
                          widget.onRefresh();
                        }
                      },
                      style: ButtonStyle.from(foregroundColor: cs.destructive),
                      icon: GlyphIcon(
                        StrideGlyphs.trash,
                        size: 16,
                        color: cs.destructive,
                      ),
                      label: const Text('删除'),
                    ),
                  ],
                ),
              ],
            ),
          );
        }),
        last: true,
      ),
    ];
  }

  List<Widget> _buildPlacesContent(BuildContext context, ColorScheme cs) {
    if (widget.places.isEmpty) {
      return [
        Card(
          inert: true,
          padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 36),
          child: Column(
            children: [
              DecoratedBox(
                decoration: ShapeDecoration(
                  color: cs.secondaryContainer,
                  shape: AppShape.xl,
                ),
                child: SizedBox.square(
                  dimension: 64,
                  child: Center(
                    child: GlyphIcon(
                      Glyphs.pin,
                      size: 32,
                      color: cs.onSecondaryContainer,
                    ),
                  ),
                ),
              ),
              const SizedBox(height: 16),
              Text(
                '暂无收藏的地点',
                style: AppTextStyle.headline.of(context),
              ),
              const SizedBox(height: 6),
              Text(
                '添加常用地点后，在主页选择「单点模拟」即可一键切换，无需反复搜索。',
                textAlign: TextAlign.center,
                style: AppTextStyle.footnote
                    .of(context)
                    .copyWith(color: cs.onSurfaceVariant, height: 1.5),
              ),
              const SizedBox(height: 18),
              Wrap(
                spacing: 10,
                runSpacing: 8,
                alignment: WrapAlignment.center,
                children: [
                  FilledButton.icon(
                    onPressed: _showAddPlaceDialog,
                    icon: GlyphIcon(
                      StrideGlyphs.add,
                      size: 16,
                      color: cs.onPrimary,
                    ),
                    label: const Text('搜索添加地点'),
                  ),
                  OutlinedButton.icon(
                    onPressed: widget.onPickPlaceOnMap,
                    icon: GlyphIcon(
                      StrideGlyphs.map,
                      size: 16,
                      color: cs.primary,
                    ),
                    label: const Text('地图选点'),
                  ),
                ],
              ),
            ],
          ),
        ),
      ];
    }

    return [
      generateSection(
        title: '常用收藏地点',
        items: widget.places.map((p) {
          return Card(
            onPressed: () => widget.onSelectPlace(p),
            child: ListRow(
              leading: DecoratedBox(
                decoration: ShapeDecoration(
                  color: cs.secondaryContainer,
                  shape: AppShape.md,
                ),
                child: SizedBox.square(
                  dimension: 38,
                  child: Center(
                    child: GlyphIcon(
                      Glyphs.pin,
                      size: 19,
                      color: cs.onSecondaryContainer,
                    ),
                  ),
                ),
              ),
              title: Text(
                p.name,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
              ),
              subtitle: Text(
                p.address.isNotEmpty
                    ? '${p.address}\nBD09: ${p.lat.toStringAsFixed(5)}, ${p.lng.toStringAsFixed(5)}'
                    : 'BD09: ${p.lat.toStringAsFixed(5)}, ${p.lng.toStringAsFixed(5)}',
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
              ),
              trailing: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  IconButton(
                    tooltip: '删除',
                    onPressed: () async {
                      await StrideBridge.deletePlace(p.id);
                      widget.onRefresh();
                    },
                    icon: GlyphIcon(
                      StrideGlyphs.trash,
                      size: 18,
                      color: cs.destructive,
                    ),
                  ),
                  const SizedBox(width: 4),
                  FilledButton(
                    onPressed: () => widget.onSelectPlace(p),
                    style: ButtonStyle.from(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 6,
                      ),
                    ),
                    child: const Text('定位'),
                  ),
                ],
              ),
            ),
          );
        }),
        last: true,
      ),
    ];
  }
}
