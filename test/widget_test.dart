import 'package:flutter_test/flutter_test.dart';
import 'package:stride/models/stride_models.dart';

void main() {
  test('formatDistance formats meters and kilometers cleanly', () {
    expect(formatDistance(418), '418 m');
    expect(formatDistance(3250), '3.25 km');
  });

  test('formatPace computes min/km accurately', () {
    expect(formatPace(0.0), '--');
    expect(formatPace(3.333333), "5'00\"/km");
  });

  test('SimConfig serializes and deserializes round-trip', () {
    const cfg = SimConfig(
      runMode: RunModeType.root,
      minSpeedMps: 2.2,
      maxSpeedMps: 3.6,
      driftEnabled: true,
      maxDriftMeters: 4.5,
      cadenceEnabled: true,
      minCadenceSpm: 165,
      maxCadenceSpm: 185,
      loopMode: LoopModeType.pingPong,
    );
    final decoded = SimConfig.fromMap(cfg.toMap());
    expect(decoded.runMode, RunModeType.root);
    expect(decoded.minSpeedMps, 2.2);
    expect(decoded.maxSpeedMps, 3.6);
    expect(decoded.maxDriftMeters, 4.5);
    expect(decoded.cadenceEnabled, true);
    expect(decoded.loopMode, LoopModeType.pingPong);
  });

  test('smoothRouteCorners preserves endpoints and adds smooth intermediate curve points', () {
    const raw = [
      GeoPoint(27.9170, 112.9204),
      GeoPoint(27.9180, 112.9204),
      GeoPoint(27.9180, 112.9214),
    ];
    final smoothed = smoothRouteCorners(raw, iterations: 2);
    expect(smoothed.length, greaterThan(raw.length));
    expect(smoothed.first.lat, raw.first.lat);
    expect(smoothed.first.lng, raw.first.lng);
    expect(smoothed.last.lat, raw.last.lat);
    expect(smoothed.last.lng, raw.last.lng);
    expect(computePolylineDistance(smoothed), greaterThan(100));
  });
}
