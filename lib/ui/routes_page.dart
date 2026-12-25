import 'package:flutter/material.dart';
import '../models/stride_models.dart';
import '../services/stride_bridge.dart';

class RoutesPage extends StatelessWidget {
  final List<SavedRouteItem> routes;
  final VoidCallback onRefresh;
  final ValueChanged<SavedRouteItem> onReplayRoute;

  const RoutesPage({
    super.key,
    required this.routes,
    required this.onRefresh,
    required this.onReplayRoute,
  });

  @override
  Widget build(BuildContext context) {
    final cs = Theme.of(context).colorScheme;

    return Scaffold(
      appBar: AppBar(
        title: const Text('路线库', style: TextStyle(fontWeight: FontWeight.bold)),
        actions: [
          FilledButton.tonalIcon(
            onPressed: () async {
              final ok = await StrideBridge.importGpx();
              if (!context.mounted) return;
              if (ok) {
                onRefresh();
                ScaffoldMessenger.of(context).showSnackBar(
                  const SnackBar(content: Text('已成功导入 GPX 路线')),
                );
              }
            },
            icon: const Icon(Icons.file_upload_outlined, size: 18),
            label: const Text('导入 GPX'),
          ),
          const SizedBox(width: 12),
        ],
      ),
      body: routes.isEmpty
          ? Center(
              child: Padding(
                padding: const EdgeInsets.all(32),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    CircleAvatar(
                      radius: 36,
                      backgroundColor: cs.primaryContainer,
                      child: Icon(Icons.route_rounded, size: 36, color: cs.onPrimaryContainer),
                    ),
                    const SizedBox(height: 16),
                    const Text(
                      '暂无已保存的路线',
                      style: TextStyle(fontSize: 17, fontWeight: FontWeight.w700),
                    ),
                    const SizedBox(height: 8),
                    Text(
                      '前往「地图」页切换到「路线模拟」，点击地图绘制轨迹并点击「保存路线」，或直接点击右上角导入 GPX 文件。',
                      textAlign: TextAlign.center,
                      style: TextStyle(fontSize: 13, color: cs.onSurfaceVariant, height: 1.5),
                    ),
                  ],
                ),
              ),
            )
          : ListView.separated(
              padding: EdgeInsets.fromLTRB(14, 10, 14, MediaQuery.of(context).padding.bottom + 16),
              itemCount: routes.length,
              separatorBuilder: (_, __) => const SizedBox(height: 10),
              itemBuilder: (ctx, i) {
                final r = routes[i];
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
                                Text(
                                  r.name,
                                  style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                                ),
                                Text(
                                  '${formatDistance(r.totalDistanceMeters)} · ${r.points.length} 个轨迹点',
                                  style: TextStyle(fontSize: 12, color: cs.onSurfaceVariant),
                                ),
                              ],
                            ),
                          ),
                          FilledButton.icon(
                            onPressed: () => onReplayRoute(r),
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
                                    TextButton(
                                      onPressed: () => Navigator.pop(dCtx, false),
                                      child: const Text('取消'),
                                    ),
                                    FilledButton(
                                      onPressed: () => Navigator.pop(dCtx, true),
                                      child: const Text('删除'),
                                    ),
                                  ],
                                ),
                              );
                              if (confirm == true) {
                                await StrideBridge.deleteRoute(r.id);
                                onRefresh();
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
            ),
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
