import 'dart:math' as math;

class GeoPoint {
  final double lat;
  final double lng;

  const GeoPoint(this.lat, this.lng);

  Map<String, double> toMap() => {'lat': lat, 'lng': lng};

  factory GeoPoint.fromMap(Map<dynamic, dynamic> m) => GeoPoint(
        (m['lat'] as num).toDouble(),
        (m['lng'] as num).toDouble(),
      );
}

enum SimMode { singlePoint, route }

enum RunModeType { noroot, root }

enum LoopModeType { once, loop, pingPong }

class SimConfig {
  final RunModeType runMode;
  final double minSpeedMps;
  final double maxSpeedMps;
  final bool driftEnabled;
  final double maxDriftMeters;
  final bool cadenceEnabled;
  final int minCadenceSpm;
  final int maxCadenceSpm;
  final bool linkCadenceToSpeed;
  final LoopModeType loopMode;
  final double altitudeMeters;
  final int updateIntervalMs;

  const SimConfig({
    this.runMode = RunModeType.noroot,
    this.minSpeedMps = 2.4,
    this.maxSpeedMps = 3.4,
    this.driftEnabled = true,
    this.maxDriftMeters = 3.5,
    this.cadenceEnabled = false,
    this.minCadenceSpm = 160,
    this.maxCadenceSpm = 180,
    this.linkCadenceToSpeed = true,
    this.loopMode = LoopModeType.pingPong,
    this.altitudeMeters = 35.0,
    this.updateIntervalMs = 500,
  });

  SimConfig copyWith({
    RunModeType? runMode,
    double? minSpeedMps,
    double? maxSpeedMps,
    bool? driftEnabled,
    double? maxDriftMeters,
    bool? cadenceEnabled,
    int? minCadenceSpm,
    int? maxCadenceSpm,
    bool? linkCadenceToSpeed,
    LoopModeType? loopMode,
    double? altitudeMeters,
    int? updateIntervalMs,
  }) {
    return SimConfig(
      runMode: runMode ?? this.runMode,
      minSpeedMps: minSpeedMps ?? this.minSpeedMps,
      maxSpeedMps: maxSpeedMps ?? this.maxSpeedMps,
      driftEnabled: driftEnabled ?? this.driftEnabled,
      maxDriftMeters: maxDriftMeters ?? this.maxDriftMeters,
      cadenceEnabled: cadenceEnabled ?? this.cadenceEnabled,
      minCadenceSpm: minCadenceSpm ?? this.minCadenceSpm,
      maxCadenceSpm: maxCadenceSpm ?? this.maxCadenceSpm,
      linkCadenceToSpeed: linkCadenceToSpeed ?? this.linkCadenceToSpeed,
      loopMode: loopMode ?? this.loopMode,
      altitudeMeters: altitudeMeters ?? this.altitudeMeters,
      updateIntervalMs: updateIntervalMs ?? this.updateIntervalMs,
    );
  }

  Map<String, dynamic> toMap() => {
        'runMode': runMode == RunModeType.root ? 'ROOT' : 'NOROOT',
        'minSpeedMps': minSpeedMps,
        'maxSpeedMps': maxSpeedMps,
        'driftEnabled': driftEnabled,
        'maxDriftMeters': maxDriftMeters,
        'cadenceEnabled': cadenceEnabled,
        'minCadenceSpm': minCadenceSpm,
        'maxCadenceSpm': maxCadenceSpm,
        'linkCadenceToSpeed': linkCadenceToSpeed,
        'loopMode': switch (loopMode) {
          LoopModeType.once => 'ONCE',
          LoopModeType.loop => 'LOOP',
          LoopModeType.pingPong => 'PING_PONG',
        },
        'altitudeMeters': altitudeMeters,
        'updateIntervalMs': updateIntervalMs,
      };

  factory SimConfig.fromMap(Map<dynamic, dynamic> m) {
    final loopStr = m['loopMode']?.toString() ?? 'PING_PONG';
    return SimConfig(
      runMode: m['runMode'] == 'ROOT' ? RunModeType.root : RunModeType.noroot,
      minSpeedMps: (m['minSpeedMps'] as num?)?.toDouble() ?? 2.4,
      maxSpeedMps: (m['maxSpeedMps'] as num?)?.toDouble() ?? 3.4,
      driftEnabled: (m['driftEnabled'] as bool?) ?? true,
      maxDriftMeters: (m['maxDriftMeters'] as num?)?.toDouble() ?? 3.5,
      cadenceEnabled: (m['cadenceEnabled'] as bool?) ?? false,
      minCadenceSpm: (m['minCadenceSpm'] as num?)?.toInt() ?? 160,
      maxCadenceSpm: (m['maxCadenceSpm'] as num?)?.toInt() ?? 180,
      linkCadenceToSpeed: (m['linkCadenceToSpeed'] as bool?) ?? true,
      loopMode: switch (loopStr) {
        'ONCE' => LoopModeType.once,
        'LOOP' => LoopModeType.loop,
        _ => LoopModeType.pingPong,
      },
      altitudeMeters: (m['altitudeMeters'] as num?)?.toDouble() ?? 35.0,
      updateIntervalMs: (m['updateIntervalMs'] as num?)?.toInt() ?? 500,
    );
  }
}

class SimSnapshot {
  final bool isRunning;
  final bool isPaused;
  final SimMode mode;
  final RunModeType runMode;
  final String routeName;
  final double bdLat;
  final double bdLng;
  final double wgsLat;
  final double wgsLng;
  final double speedMps;
  final double driftMeters;
  final double distanceTraveledMeters;
  final double totalDistanceMeters;
  final double progress;
  final int cadenceSpm;
  final int totalSteps;
  final String errorMessage;

  const SimSnapshot({
    this.isRunning = false,
    this.isPaused = false,
    this.mode = SimMode.singlePoint,
    this.runMode = RunModeType.noroot,
    this.routeName = '',
    this.bdLat = 39.90923,
    this.bdLng = 116.397428,
    this.wgsLat = 39.9030,
    this.wgsLng = 116.3845,
    this.speedMps = 0,
    this.driftMeters = 0,
    this.distanceTraveledMeters = 0,
    this.totalDistanceMeters = 0,
    this.progress = 0,
    this.cadenceSpm = 0,
    this.totalSteps = 0,
    this.errorMessage = '',
  });

  factory SimSnapshot.fromMap(Map<dynamic, dynamic> m) {
    return SimSnapshot(
      isRunning: (m['isRunning'] as bool?) ?? false,
      isPaused: (m['isPaused'] as bool?) ?? false,
      mode: m['mode'] == 'ROUTE' ? SimMode.route : SimMode.singlePoint,
      runMode: m['runMode'] == 'ROOT' ? RunModeType.root : RunModeType.noroot,
      routeName: m['routeName']?.toString() ?? '',
      bdLat: (m['bdLat'] as num?)?.toDouble() ?? 39.90923,
      bdLng: (m['bdLng'] as num?)?.toDouble() ?? 116.397428,
      wgsLat: (m['wgsLat'] as num?)?.toDouble() ?? 39.9030,
      wgsLng: (m['wgsLng'] as num?)?.toDouble() ?? 116.3845,
      speedMps: (m['speedMps'] as num?)?.toDouble() ?? 0.0,
      driftMeters: (m['driftMeters'] as num?)?.toDouble() ?? 0.0,
      distanceTraveledMeters: (m['distanceTraveledMeters'] as num?)?.toDouble() ?? 0.0,
      totalDistanceMeters: (m['totalDistanceMeters'] as num?)?.toDouble() ?? 0.0,
      progress: (m['progress'] as num?)?.toDouble() ?? 0.0,
      cadenceSpm: (m['cadenceSpm'] as num?)?.toInt() ?? 0,
      totalSteps: (m['totalSteps'] as num?)?.toInt() ?? 0,
      errorMessage: m['errorMessage']?.toString() ?? '',
    );
  }
}

class PlaceSuggestion {
  final String key;
  final String city;
  final String district;
  final String address;
  final double lat;
  final double lng;

  const PlaceSuggestion({
    required this.key,
    required this.city,
    required this.district,
    required this.address,
    required this.lat,
    required this.lng,
  });

  String get subtitle {
    final parts = [city, district, address].where((e) => e.isNotEmpty).toList();
    return parts.join(' · ');
  }

  factory PlaceSuggestion.fromMap(Map<dynamic, dynamic> m) => PlaceSuggestion(
        key: m['key']?.toString() ?? '',
        city: m['city']?.toString() ?? '',
        district: m['district']?.toString() ?? '',
        address: m['address']?.toString() ?? '',
        lat: (m['lat'] as num).toDouble(),
        lng: (m['lng'] as num).toDouble(),
      );
}

class SavedRouteItem {
  final int id;
  final String name;
  final List<GeoPoint> points;
  final double totalDistanceMeters;
  final double minSpeedMps;
  final double maxSpeedMps;
  final bool driftEnabled;
  final double maxDriftMeters;
  final bool cadenceEnabled;
  final int minCadenceSpm;
  final int maxCadenceSpm;
  final LoopModeType loopMode;

  const SavedRouteItem({
    required this.id,
    required this.name,
    required this.points,
    required this.totalDistanceMeters,
    required this.minSpeedMps,
    required this.maxSpeedMps,
    required this.driftEnabled,
    required this.maxDriftMeters,
    required this.cadenceEnabled,
    required this.minCadenceSpm,
    required this.maxCadenceSpm,
    required this.loopMode,
  });

  factory SavedRouteItem.fromMap(Map<dynamic, dynamic> m) {
    final ptsRaw = (m['points'] as List<dynamic>?) ?? [];
    final loopStr = m['loopMode']?.toString() ?? 'ONCE';
    return SavedRouteItem(
      id: (m['id'] as num).toInt(),
      name: m['name']?.toString() ?? '未命名路线',
      points: ptsRaw.map((e) => GeoPoint.fromMap(e as Map)).toList(),
      totalDistanceMeters: (m['totalDistanceMeters'] as num?)?.toDouble() ?? 0.0,
      minSpeedMps: (m['minSpeedMps'] as num?)?.toDouble() ?? 2.4,
      maxSpeedMps: (m['maxSpeedMps'] as num?)?.toDouble() ?? 3.4,
      driftEnabled: (m['driftEnabled'] as bool?) ?? true,
      maxDriftMeters: (m['maxDriftMeters'] as num?)?.toDouble() ?? 3.5,
      cadenceEnabled: (m['cadenceEnabled'] as bool?) ?? false,
      minCadenceSpm: (m['minCadenceSpm'] as num?)?.toInt() ?? 160,
      maxCadenceSpm: (m['maxCadenceSpm'] as num?)?.toInt() ?? 180,
      loopMode: switch (loopStr) {
        'LOOP' => LoopModeType.loop,
        'PING_PONG' => LoopModeType.pingPong,
        _ => LoopModeType.once,
      },
    );
  }
}

class SavedPlaceItem {
  final int id;
  final String name;
  final String address;
  final double lat;
  final double lng;

  const SavedPlaceItem({
    required this.id,
    required this.name,
    required this.address,
    required this.lat,
    required this.lng,
  });

  factory SavedPlaceItem.fromMap(Map<dynamic, dynamic> m) => SavedPlaceItem(
        id: (m['id'] as num).toInt(),
        name: m['name']?.toString() ?? '收藏地点',
        address: m['address']?.toString() ?? '',
        lat: (m['lat'] as num).toDouble(),
        lng: (m['lng'] as num).toDouble(),
      );
}

class UpdateProgress {
  final bool isDownloading;
  final int downloadedBytes;
  final int totalBytes;
  final int percent;
  final String source;
  final String assetName;

  const UpdateProgress({
    this.isDownloading = false,
    this.downloadedBytes = 0,
    this.totalBytes = 0,
    this.percent = 0,
    this.source = '',
    this.assetName = '',
  });

  UpdateProgress copyWith({
    bool? isDownloading,
    int? downloadedBytes,
    int? totalBytes,
    int? percent,
    String? source,
    String? assetName,
  }) {
    return UpdateProgress(
      isDownloading: isDownloading ?? this.isDownloading,
      downloadedBytes: downloadedBytes ?? this.downloadedBytes,
      totalBytes: totalBytes ?? this.totalBytes,
      percent: percent ?? this.percent,
      source: source ?? this.source,
      assetName: assetName ?? this.assetName,
    );
  }
}

class RootStatus {
  final bool hasSu;
  final bool rootGranted;
  final bool xposedActive;
  final bool worldReadablePrefs;

  const RootStatus({
    this.hasSu = false,
    this.rootGranted = false,
    this.xposedActive = false,
    this.worldReadablePrefs = false,
  });
}

class RootEnvSummary {
  final String androidRelease;
  final int sdkInt;
  final String abi;
  final String rootManagerPkg;
  final String rootManagerName;

  const RootEnvSummary({
    this.androidRelease = '',
    this.sdkInt = 0,
    this.abi = 'arm64-v8a',
    this.rootManagerPkg = '',
    this.rootManagerName = '未检测到管理器',
  });

  bool get hasRootManager => rootManagerPkg.isNotEmpty;

  factory RootEnvSummary.fromMap(Map<dynamic, dynamic> m) => RootEnvSummary(
        androidRelease: m['androidRelease']?.toString() ?? '',
        sdkInt: (m['sdkInt'] as num?)?.toInt() ?? 0,
        abi: m['abi']?.toString() ?? 'arm64-v8a',
        rootManagerPkg: m['rootManagerPkg']?.toString() ?? '',
        rootManagerName: m['rootManagerName']?.toString() ?? '未检测到管理器',
      );
}

class RootModuleRelease {
  final String id;
  final String title;
  final String tagName;
  final String fileName;
  final String downloadUrl;
  final int sizeBytes;
  final String matchReason;
  final String releaseNotes;

  const RootModuleRelease({
    required this.id,
    required this.title,
    required this.tagName,
    required this.fileName,
    required this.downloadUrl,
    required this.sizeBytes,
    required this.matchReason,
    required this.releaseNotes,
  });

  factory RootModuleRelease.fromMap(Map<dynamic, dynamic> m) => RootModuleRelease(
        id: m['id']?.toString() ?? '',
        title: m['title']?.toString() ?? '',
        tagName: m['tagName']?.toString() ?? '',
        fileName: m['fileName']?.toString() ?? '',
        downloadUrl: m['downloadUrl']?.toString() ?? '',
        sizeBytes: (m['sizeBytes'] as num?)?.toInt() ?? 0,
        matchReason: m['matchReason']?.toString() ?? '',
        releaseNotes: m['releaseNotes']?.toString() ?? '',
      );
}

class ModuleDownloadProgress {
  final bool isDownloading;
  final String id;
  final String title;
  final String fileName;
  final int downloadedBytes;
  final int totalBytes;
  final int percent;

  const ModuleDownloadProgress({
    this.isDownloading = false,
    this.id = '',
    this.title = '',
    this.fileName = '',
    this.downloadedBytes = 0,
    this.totalBytes = 0,
    this.percent = 0,
  });

  ModuleDownloadProgress copyWith({
    bool? isDownloading,
    String? id,
    String? title,
    String? fileName,
    int? downloadedBytes,
    int? totalBytes,
    int? percent,
  }) {
    return ModuleDownloadProgress(
      isDownloading: isDownloading ?? this.isDownloading,
      id: id ?? this.id,
      title: title ?? this.title,
      fileName: fileName ?? this.fileName,
      downloadedBytes: downloadedBytes ?? this.downloadedBytes,
      totalBytes: totalBytes ?? this.totalBytes,
      percent: percent ?? this.percent,
    );
  }
}

String formatDistance(double meters) {
  if (meters >= 1000.0) {
    return '${(meters / 1000.0).toStringAsFixed(2)} km';
  }
  return '${meters.toStringAsFixed(0)} m';
}

String formatPace(double mps) {
  if (mps <= 0.1) return '--';
  final secPerKm = (1000.0 / mps).round();
  final mins = secPerKm ~/ 60;
  final secs = secPerKm % 60;
  return "$mins'${secs.toString().padLeft(2, '0')}\"/km";
}

double haversineMeters(GeoPoint a, GeoPoint b) {
  const r = 6371008.8;
  final dLat = (b.lat - a.lat) * math.pi / 180.0;
  final dLng = (b.lng - a.lng) * math.pi / 180.0;
  final lat1 = a.lat * math.pi / 180.0;
  final lat2 = b.lat * math.pi / 180.0;
  final h = math.sin(dLat / 2) * math.sin(dLat / 2) +
      math.cos(lat1) * math.cos(lat2) * math.sin(dLng / 2) * math.sin(dLng / 2);
  return 2 * r * math.atan2(math.sqrt(h), math.sqrt(1 - h));
}

double computePolylineDistance(List<GeoPoint> points) {
  if (points.length < 2) return 0.0;
  double total = 0.0;
  for (int i = 1; i < points.length; i++) {
    total += haversineMeters(points[i - 1], points[i]);
  }
  return total;
}

/// Chaikin corner-cutting curve smoothing: turns sharp polyline corners into smooth
/// natural running curves while preserving the exact start and end points.
List<GeoPoint> smoothRouteCorners(List<GeoPoint> raw, {int iterations = 2}) {
  if (raw.length < 3 || iterations <= 0) return List<GeoPoint>.from(raw);
  var pts = List<GeoPoint>.from(raw);
  for (int iter = 0; iter < iterations; iter++) {
    final next = <GeoPoint>[pts.first];
    for (int i = 0; i < pts.length - 1; i++) {
      final p0 = pts[i];
      final p1 = pts[i + 1];
      final q = GeoPoint(p0.lat * 0.75 + p1.lat * 0.25, p0.lng * 0.75 + p1.lng * 0.25);
      final r = GeoPoint(p0.lat * 0.25 + p1.lat * 0.75, p0.lng * 0.25 + p1.lng * 0.75);
      if (i > 0) next.add(q);
      if (i < pts.length - 2) next.add(r);
    }
    next.add(pts.last);
    pts = next;
  }
  return pts;
}
