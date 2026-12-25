import 'dart:async';
import 'package:flutter/material.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';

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

  Future<void> _showAddPlaceDialog() async {
    final nameCtrl = TextEditingController();
    final searchCtrl = TextEditingController();
    final latCtrl = TextEditingController();
    final lngCtrl = TextEditingController();
    List<PlaceSuggestion> suggestions = [];
    Timer? debounce;

    final saved = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setDialogState) => AlertDialog(
          title: const Text('添加收藏地点'),
          content: SizedBox(
            width: double.maxFinite,
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  TextField(
                    controller: searchCtrl,
                    decoration: const InputDecoration(
                      labelText: '搜索地点（自动填充坐标）',
                      prefixIcon: Icon(Icons.search_rounded),
                      border: OutlineInputBorder(),
                      isDense: true,
                    ),
                    onChanged: (v) {
                      debounce?.cancel();
                      if (v.trim().isEmpty) {
                        setDialogState(() => suggestions = []);
                        return;
                      }
                      debounce = Timer(const Duration(milliseconds: 280), () async {
                        final res = await StrideBridge.searchSuggestions(v.trim());
                        if (ctx.mounted) {
                          setDialogState(() => suggestions = res.take(5).toList());
                        }
                      });
                    },
                  ),
                  if (suggestions.isNotEmpty)
                    Container(
                      margin: const EdgeInsets.only(top: 6),
                      constraints: const BoxConstraints(maxHeight: 150),
                      decoration: BoxDecoration(
                        border: Border.all(color: Theme.of(ctx).colorScheme.outlineVariant),
                        borderRadius: BorderRadius.circular(12),
                      ),
                      child: ListView.separated(
                        shrinkWrap: true,
                        itemCount: suggestions.length,
                        separatorBuilder: (_, __) => const Divider(height: 1),
                        itemBuilder: (_, idx) {
                          final s = suggestions[idx];
                          return ListTile(
                            dense: true,
                            title: Text(s.key, maxLines: 1, overflow: TextOverflow.ellipsis),
                            subtitle: s.subtitle.isNotEmpty
                                ? Text(s.subtitle, maxLines: 1, overflow: TextOverflow.ellipsis)
                                : null,
                            onTap: () {
                              nameCtrl.text = s.key;
                              latCtrl.text = s.lat.toStringAsFixed(6);
                              lngCtrl.text = s.lng.toStringAsFixed(6);
                              setDialogState(() => suggestions = []);
                            },
                          );
                        },
                      ),
                    ),
                  const SizedBox(height: 10),
                  TextField(
                    controller: nameCtrl,
                    decoration: const InputDecoration(
                      labelText: '地点名称',
                      hintText: '例如：学校操场 / 公司',
                      border: OutlineInputBorder(),
                      isDense: true,
                    ),
                  ),
                  const SizedBox(height: 10),
                  Row(
                    children: [
                      Expanded(
                        child: TextField(
                          controller: latCtrl,
                          keyboardType: const TextInputType.numberWithOptions(decimal: true, signed: true),
                          decoration: const InputDecoration(
                            labelText: '纬度 (BD09)',
                            border: OutlineInputBorder(),
                            isDense: true,
                          ),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: TextField(
                          controller: lngCtrl,
                          keyboardType: const TextInputType.numberWithOptions(decimal: true, signed: true),
                          decoration: const InputDecoration(
                            labelText: '经度 (BD09)',
                            border: OutlineInputBorder(),
                            isDense: true,
                          ),
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),
          actions: [
            TextButton.icon(
              onPressed: () {
                Navigator.pop(ctx, false);
                widget.onPickPlaceOnMap();
              },
              icon: const Icon(Icons.map_rounded, size: 16),
              label: const Text('去地图选点'),
            ),
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('取消')),
            FilledButton(
              onPressed: () async {
                final lat = double.tryParse(latCtrl.text.trim());
                final lng = double.tryParse(lngCtrl.text.trim());
                final name = nameCtrl.text.trim();
                if (name.isEmpty || lat == null || lng == null) {
                  ScaffoldMessenger.of(ctx).showSnackBar(
                    const SnackBar(content: Text('请填写名称并选择或输入有效经纬度')),
                  );
                  return;
                }
                await StrideBridge.savePlace(
                  name: name,
                  address: searchCtrl.text.trim().isNotEmpty ? searchCtrl.text.trim() : name,
                  lat: lat,
                  lng: lng,
                );
                if (ctx.mounted) Navigator.pop(ctx, true);
              },
              child: const Text('保存'),
            ),
          ],
        ),
      ),
    );
    debounce?.cancel();
    if (saved == true) {
      widget.onRefresh();
    }
  }

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    final bottomPad = MediaQuery.of(context).padding.bottom + 16;

    return Scaffold(
      appBar: AppBar(
        title: const Text('路线与地点库', style: TextStyle(fontWeight: FontWeight.bold)),
        actions: [
          if (_segment == 0) ...[
            IconButton(
              tooltip: '导入 GPX',
              onPressed: () async {
                final ok = await StrideBridge.importGpx();
                if (!context.mounted) return;
                if (ok) {
                  widget.onRefresh();
                  ScaffoldMessenger.of(context).showSnackBar(
                    const SnackBar(content: Text('已成功导入 GPX 路线')),
                  );
                }
              },
              icon: const Icon(Icons.file_upload_outlined),
            ),
            Padding(
              padding: const EdgeInsets.only(right: 12),
              child: FilledButton.tonalIcon(
                onPressed: widget.onCreateRouteOnMap,
                icon: const Icon(Icons.add_rounded, size: 18),
                label: const Text('添加路线'),
              ),
            ),
          ] else
            Padding(
              padding: const EdgeInsets.only(right: 12),
              child: FilledButton.tonalIcon(
                onPressed: _showAddPlaceDialog,
                icon: const Icon(Icons.add_location_alt_rounded, size: 18),
                label: const Text('添加地点'),
              ),
            ),
        ],
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(14, 6, 14, 8),
            child: SizedBox(
              width: double.infinity,
              child: SegmentedButton<int>(
                segments: [
                  ButtonSegment(
                    value: 0,
                    icon: const Icon(Icons.route_rounded, size: 17),
                    label: Text('路线 (${widget.routes.length})'),
                  ),
                  ButtonSegment(
                    value: 1,
                    icon: const Icon(Icons.place_rounded, size: 17),
                    label: Text('地点 (${widget.places.length})'),
                  ),
                ],
                selected: {_segment},
                onSelectionChanged: (s) => setState(() => _segment = s.first),
              ),
            ),
          ),
          Expanded(
            child: _segment == 0
                ? _buildRoutesList(context, cs, bottomPad)
                : _buildPlacesList(context, cs, bottomPad),
          ),
        ],
      ),
    );
  }

  Widget _buildRoutesList(BuildContext context, ColorScheme cs, double bottomPad) {
    if (widget.routes.isEmpty) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(32),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              CircleAvatar(
                radius: 34,
                backgroundColor: cs.primaryContainer,
                child: Icon(Icons.route_rounded, size: 34, color: cs.onPrimaryContainer),
              ),
              const SizedBox(height: 14),
              const Text('暂无已保存的路线', style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
              const SizedBox(height: 6),
              Text(
                '在地图绘制路线保存，或导入标准 GPX 轨迹文件后，主页即可直接快速选用与回放。',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 13, color: cs.onSurfaceVariant, height: 1.5),
              ),
              const SizedBox(height: 16),
              FilledButton.icon(
                onPressed: widget.onCreateRouteOnMap,
                icon: const Icon(Icons.add_road_rounded),
                label: const Text('前往地图添加路线'),
              ),
            ],
          ),
        ),
      );
    }

    return ListView.separated(
      padding: EdgeInsets.fromLTRB(14, 6, 14, bottomPad),
      itemCount: widget.routes.length,
      separatorBuilder: (_, __) => const SizedBox(height: 10),
      itemBuilder: (ctx, i) {
        final r = widget.routes[i];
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
                  CircleAvatar(
                    radius: 18,
                    backgroundColor: cs.primaryContainer,
                    child: Icon(Icons.timeline_rounded, size: 20, color: cs.onPrimaryContainer),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(r.name, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15)),
                        Text(
                          '${formatDistance(r.totalDistanceMeters)} · ${r.points.length} 个轨迹点',
                          style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant),
                        ),
                      ],
                    ),
                  ),
                  FilledButton.icon(
                    onPressed: () => widget.onReplayRoute(r),
                    icon: const Icon(Icons.play_arrow_rounded, size: 18),
                    label: const Text('回放'),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              Wrap(
                spacing: 6,
                runSpacing: 6,
                children: [
                  _TagPill('${r.minSpeedMps.toStringAsFixed(1)}~${r.maxSpeedMps.toStringAsFixed(1)} m/s'),
                  _TagPill(r.driftEnabled ? '偏移 ±${r.maxDriftMeters.toStringAsFixed(1)}m' : '无偏移'),
                  if (r.cadenceEnabled) _TagPill('步频 ${r.minCadenceSpm}~${r.maxCadenceSpm}'),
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
                        ScaffoldMessenger.of(context).showSnackBar(
                          const SnackBar(content: Text('GPX 轨迹已导出')),
                        );
                      }
                    },
                    icon: const Icon(Icons.file_download_outlined, size: 16),
                    label: const Text('导出 GPX'),
                  ),
                  TextButton.icon(
                    onPressed: () async {
                      final confirm = await showDialog<bool>(
                        context: context,
                        builder: (dCtx) => AlertDialog(
                          title: const Text('删除路线'),
                          content: Text('确定删除「${r.name}」吗？'),
                          actions: [
                            TextButton(onPressed: () => Navigator.pop(dCtx, false), child: const Text('取消')),
                            FilledButton(onPressed: () => Navigator.pop(dCtx, true), child: const Text('删除')),
                          ],
                        ),
                      );
                      if (confirm == true) {
                        await StrideBridge.deleteRoute(r.id);
                        widget.onRefresh();
                      }
                    },
                    icon: Icon(Icons.delete_outline_rounded, size: 16, color: cs.error),
                    label: Text('删除', style: TextStyle(color: cs.error)),
                  ),
                ],
              ),
            ],
          ),
        );
      },
    );
  }

  Widget _buildPlacesList(BuildContext context, ColorScheme cs, double bottomPad) {
    if (widget.places.isEmpty) {
      return Center(
        child: Padding(
          padding: const EdgeInsets.all(32),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              CircleAvatar(
                radius: 34,
                backgroundColor: cs.secondaryContainer,
                child: Icon(Icons.place_rounded, size: 34, color: cs.onSecondaryContainer),
              ),
              const SizedBox(height: 14),
              const Text('暂无收藏的地点', style: TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
              const SizedBox(height: 6),
              Text(
                '添加常用地点后，在主页选择「单点模拟」即可一键切换，无需反复搜索。',
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 13, color: cs.onSurfaceVariant, height: 1.5),
              ),
              const SizedBox(height: 16),
              Wrap(
                spacing: 10,
                children: [
                  FilledButton.icon(
                    onPressed: _showAddPlaceDialog,
                    icon: const Icon(Icons.add_location_alt_rounded),
                    label: const Text('搜索添加地点'),
                  ),
                  OutlinedButton.icon(
                    onPressed: widget.onPickPlaceOnMap,
                    icon: const Icon(Icons.map_rounded),
                    label: const Text('地图选点'),
                  ),
                ],
              ),
            ],
          ),
        ),
      );
    }

    return ListView.separated(
      padding: EdgeInsets.fromLTRB(14, 6, 14, bottomPad),
      itemCount: widget.places.length,
      separatorBuilder: (_, __) => const SizedBox(height: 10),
      itemBuilder: (ctx, i) {
        final p = widget.places[i];
        return Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: cs.surfaceContainerLow,
            borderRadius: BorderRadius.circular(18),
            border: Border.all(color: cs.outlineVariant.withValues(alpha: 0.45)),
          ),
          child: Row(
            children: [
              CircleAvatar(
                radius: 18,
                backgroundColor: cs.secondaryContainer,
                child: Icon(Icons.location_on_rounded, size: 20, color: cs.onSecondaryContainer),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(p.name, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15)),
                    if (p.address.isNotEmpty)
                      Text(
                        p.address,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant),
                      ),
                    Text(
                      'BD09: ${p.lat.toStringAsFixed(5)}, ${p.lng.toStringAsFixed(5)}',
                      style: TextStyle(fontSize: 11, color: cs.onSurfaceVariant),
                    ),
                  ],
                ),
              ),
              IconButton(
                tooltip: '删除',
                onPressed: () async {
                  await StrideBridge.deletePlace(p.id);
                  widget.onRefresh();
                },
                icon: Icon(Icons.delete_outline_rounded, color: cs.error, size: 20),
              ),
              FilledButton.tonal(
                onPressed: () => widget.onSelectPlace(p),
                child: const Text('定位'),
              ),
            ],
          ),
        );
      },
    );
  }
}

class _TagPill extends StatelessWidget {
  final String text;
  const _TagPill(this.text);

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      decoration: BoxDecoration(
        color: cs.secondaryContainer.withValues(alpha: 0.7),
        borderRadius: BorderRadius.circular(8),
      ),
      child: Text(
        text,
        style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600, color: cs.onSecondaryContainer),
      ),
    );
  }
}
