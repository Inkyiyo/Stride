import 'dart:async';
import 'package:flutter/services.dart';
import '../models/stride_models.dart';

class StrideBridge {
  static const MethodChannel _method = MethodChannel('com.stride.location/bridge');
  static const EventChannel _events = EventChannel('com.stride.location/events');

  static Stream<Map<dynamic, dynamic>>? _eventStream;

  static Stream<Map<dynamic, dynamic>> get events {
    _eventStream ??= _events
        .receiveBroadcastStream()
        .map((e) => e as Map<dynamic, dynamic>)
        .asBroadcastStream();
    return _eventStream!;
  }

  static Future<void> requestPermissions() => _method.invokeMethod('requestPermissions');

  static Future<List<PlaceSuggestion>> searchSuggestions(String query, {String city = ''}) async {
    final res = await _method.invokeMethod<List<dynamic>>('searchSuggestions', {
      'query': query,
      'city': city,
    });
    if (res == null) return [];
    return res.map((e) => PlaceSuggestion.fromMap(e as Map)).toList();
  }

  static Future<Map<String, String>> reverseGeocode(double lat, double lng) async {
    final res = await _method.invokeMethod<Map<dynamic, dynamic>>('reverseGeocode', {
      'lat': lat,
      'lng': lng,
    });
    return {
      'address': res?['address']?.toString() ?? '已选位置',
      'city': res?['city']?.toString() ?? '',
    };
  }

  static Future<GeoPoint> bd09ToWgs84(double lat, double lng) async {
    final res = await _method.invokeMethod<Map<dynamic, dynamic>>('bd09ToWgs84', {
      'lat': lat,
      'lng': lng,
    });
    return GeoPoint(
      (res?['lat'] as num?)?.toDouble() ?? lat,
      (res?['lng'] as num?)?.toDouble() ?? lng,
    );
  }

  static Future<double> computeDistance(List<GeoPoint> points) async {
    if (points.length < 2) return 0.0;
    final res = await _method.invokeMethod<num>('computeDistance', {
      'points': points.map((p) => p.toMap()).toList(),
    });
    return res?.toDouble() ?? 0.0;
  }

  static Future<List<GeoPoint>> planRoute(
    GeoPoint start,
    GeoPoint end, {
    required bool walking,
  }) async {
    final res = await _method.invokeMethod<List<dynamic>>('planRoute', {
      'startLat': start.lat,
      'startLng': start.lng,
      'endLat': end.lat,
      'endLng': end.lng,
      'walking': walking,
    });
    if (res == null) return [];
    return res.map((e) => GeoPoint.fromMap(e as Map)).toList();
  }

  static Future<Map<dynamic, dynamic>?> locateMe() async {
    return await _method.invokeMethod<Map<dynamic, dynamic>>('locateMe');
  }

  static Future<void> moveCamera(double lat, double lng, {double zoom = 16.5}) =>
      _method.invokeMethod('moveCamera', {'lat': lat, 'lng': lng, 'zoom': zoom});

  static Future<void> fitRouteBounds(List<GeoPoint> points) =>
      _method.invokeMethod('fitRouteBounds', {
        'points': points.map((p) => p.toMap()).toList(),
      });

  static Future<void> setSatellite(bool enabled) =>
      _method.invokeMethod('setSatellite', {'enabled': enabled});

  static Future<void> syncMapOverlays({
    required SimMode mode,
    required GeoPoint singlePoint,
    required List<GeoPoint> routePoints,
  }) =>
      _method.invokeMethod('syncMapOverlays', {
        'mode': mode == SimMode.route ? 'ROUTE' : 'SINGLE_POINT',
        'singleLat': singlePoint.lat,
        'singleLng': singlePoint.lng,
        'routePoints': routePoints.map((p) => p.toMap()).toList(),
      });

  static Future<SimConfig> loadConfig() async {
    final res = await _method.invokeMethod<Map<dynamic, dynamic>>('loadConfig');
    return res != null ? SimConfig.fromMap(res) : const SimConfig();
  }

  static Future<void> saveConfig(SimConfig config) =>
      _method.invokeMethod('saveConfig', config.toMap());

  static Future<void> startSingleMock(GeoPoint point, SimConfig config) =>
      _method.invokeMethod('startSingleMock', {
        'lat': point.lat,
        'lng': point.lng,
        'config': config.toMap(),
      });

  static Future<void> updateSinglePoint(GeoPoint point) =>
      _method.invokeMethod('updateSinglePoint', {
        'lat': point.lat,
        'lng': point.lng,
      });

  static Future<void> startRouteMock(
    String routeName,
    List<GeoPoint> points,
    SimConfig config,
  ) =>
      _method.invokeMethod('startRouteMock', {
        'routeName': routeName,
        'points': points.map((p) => p.toMap()).toList(),
        'config': config.toMap(),
      });

  static Future<void> togglePause() => _method.invokeMethod('togglePause');

  static Future<void> seekRoute(double progress) =>
      _method.invokeMethod('seekRoute', {'progress': progress});

  static Future<void> stopMock() => _method.invokeMethod('stopMock');

  static Future<bool> toggleJoystick() async {
    final res = await _method.invokeMethod<bool>('toggleJoystick');
    return res ?? false;
  }

  static Future<List<SavedRouteItem>> listRoutes() async {
    final res = await _method.invokeMethod<List<dynamic>>('listRoutes');
    if (res == null) return [];
    return res.map((e) => SavedRouteItem.fromMap(e as Map)).toList();
  }

  static Future<int> saveRoute(
    String name,
    List<GeoPoint> points,
    SimConfig config,
  ) async {
    final res = await _method.invokeMethod<num>('saveRoute', {
      'name': name,
      'points': points.map((p) => p.toMap()).toList(),
      'config': config.toMap(),
    });
    return res?.toInt() ?? -1;
  }

  static Future<void> deleteRoute(int id) =>
      _method.invokeMethod('deleteRoute', {'id': id});

  static Future<bool> importGpx() async {
    return (await _method.invokeMethod<bool>('importGpx')) ?? false;
  }

  static Future<bool> exportGpx(int id, String name) async {
    return (await _method.invokeMethod<bool>('exportGpx', {'id': id, 'name': name})) ?? false;
  }

  static Future<RootStatus> checkRootStatus() async {
    final res = await _method.invokeMethod<Map<dynamic, dynamic>>('checkRootStatus');
    return RootStatus(
      hasSu: (res?['hasSu'] as bool?) ?? false,
      rootGranted: (res?['rootGranted'] as bool?) ?? false,
      xposedActive: (res?['xposedActive'] as bool?) ?? false,
      worldReadablePrefs: (res?['worldReadablePrefs'] as bool?) ?? false,
    );
  }

  static Future<bool> openDeveloperOptions() async {
    return (await _method.invokeMethod<bool>('openDeveloperOptions')) ?? false;
  }

  static Future<String> getLogs() async {
    return (await _method.invokeMethod<String>('getLogs')) ?? '';
  }

  static Future<void> clearLogs() => _method.invokeMethod('clearLogs');

  static Future<bool> exportLogs() async {
    return (await _method.invokeMethod<bool>('exportLogs')) ?? false;
  }

  static Future<bool> isIgnoringBatteryOptimizations() async {
    return (await _method.invokeMethod<bool>('isIgnoringBatteryOptimizations')) ?? false;
  }

  static Future<bool> requestIgnoreBatteryOptimizations() async {
    return (await _method.invokeMethod<bool>('requestIgnoreBatteryOptimizations')) ?? false;
  }

  static Future<Map<String, String>> getAppInfo() async {
    final res = await _method.invokeMethod<Map<dynamic, dynamic>>('getAppInfo');
    return {
      'versionName': res?['versionName']?.toString() ?? '2.4.2',
      'repoUrl': res?['repoUrl']?.toString() ?? 'https://github.com/Inkyiyo/Stride',
      'gitlabRepoUrl': res?['gitlabRepoUrl']?.toString() ?? 'https://gitlab.com/inkyiyo/stride',
      'abi': res?['abi']?.toString() ?? 'arm64-v8a',
    };
  }

  static Future<bool> openUrl(String url) async {
    return (await _method.invokeMethod<bool>('openUrl', {'url': url})) ?? false;
  }

  static Future<Map<dynamic, dynamic>> checkGithubUpdate() async {
    final res = await _method.invokeMethod<Map<dynamic, dynamic>>('checkGithubUpdate');
    return res ?? {};
  }

  static Future<bool> downloadAndInstallUpdate(String url) async {
    return (await _method.invokeMethod<bool>('downloadAndInstallUpdate', {'url': url})) ?? false;
  }

  static Future<bool> isOnboardingDone() async {
    return (await _method.invokeMethod<bool>('isOnboardingDone')) ?? false;
  }

  static Future<void> setOnboardingDone(bool done) =>
      _method.invokeMethod('setOnboardingDone', {'done': done});

  static Future<Map<String, bool>> getPermissionsStatus() async {
    final res = await _method.invokeMethod<Map<dynamic, dynamic>>('getPermissionsStatus');
    return {
      'locationGranted': (res?['locationGranted'] as bool?) ?? false,
      'notificationGranted': (res?['notificationGranted'] as bool?) ?? false,
      'batteryWhitelisted': (res?['batteryWhitelisted'] as bool?) ?? false,
    };
  }

  static Future<Map<dynamic, dynamic>?> getLastLocation() async {
    return await _method.invokeMethod<Map<dynamic, dynamic>>('getLastLocation');
  }

  static Future<bool> openAppDetails() async {
    return (await _method.invokeMethod<bool>('openAppDetails')) ?? false;
  }

  static Future<List<SavedPlaceItem>> listPlaces() async {
    final res = await _method.invokeMethod<List<dynamic>>('listPlaces');
    if (res == null) return [];
    return res.map((e) => SavedPlaceItem.fromMap(e as Map)).toList();
  }

  static Future<int> savePlace({
    required String name,
    required String address,
    required double lat,
    required double lng,
  }) async {
    final res = await _method.invokeMethod<num>('savePlace', {
      'name': name,
      'address': address,
      'lat': lat,
      'lng': lng,
    });
    return res?.toInt() ?? -1;
  }

  static Future<void> deletePlace(int id) =>
      _method.invokeMethod('deletePlace', {'id': id});

  static Future<RootEnvSummary> getRootEnvSummary() async {
    final res = await _method.invokeMethod<Map<dynamic, dynamic>>('getRootEnvSummary');
    return res != null ? RootEnvSummary.fromMap(res) : const RootEnvSummary();
  }

  static Future<List<RootModuleRelease>> fetchRootModules() async {
    final res = await _method.invokeMethod<List<dynamic>>('fetchRootModules');
    if (res == null) return [];
    return res.map((e) => RootModuleRelease.fromMap(e as Map)).toList();
  }

  static Future<String> downloadRootModule({
    required String id,
    required String fileName,
    required String url,
  }) async {
    final res = await _method.invokeMethod<String>('downloadRootModule', {
      'id': id,
      'fileName': fileName,
      'url': url,
    });
    return res ?? 'Download/Stride/$fileName';
  }

  static Future<bool> openRootManager() async {
    return (await _method.invokeMethod<bool>('openRootManager')) ?? false;
  }
}
