import assert from 'node:assert/strict';
import path from 'node:path';
import { afterEach, describe, it } from 'node:test';
import { renderToStaticMarkup } from 'react-dom/server';
import { createServer } from 'vite';
import { fetchRealRoute, type RouteResult } from '../src/services/routeService.ts';
import {
  deriveActiveRoute,
  getRoutePolylineStyles,
  getRouteStatusDisplay,
  shouldRevalidateRoute,
} from '../src/components/map/routePresentation.ts';

const ORIGINAL_FETCH = globalThis.fetch;

afterEach(() => {
  globalThis.fetch = ORIGINAL_FETCH;
});

const SAMPLE_WAYPOINTS = [
  { lat: 35.6762, lng: 139.6503 },
  { lat: 35.6895, lng: 139.6917 },
];

describe('fetchRealRoute provenance and fallback handling', () => {
  it('returns status "routed" with road geometry and OSRM duration on success', async () => {
    globalThis.fetch = async () =>
      new Response(
        JSON.stringify({
          code: 'Ok',
          routes: [
            {
              distance: 2450,
              duration: 1860,
              geometry: {
                coordinates: [
                  [139.6503, 35.6762],
                  [139.67, 35.681],
                  [139.6917, 35.6895],
                ],
              },
            },
          ],
        }),
        { status: 200, headers: { 'Content-Type': 'application/json' } }
      );

    const result: RouteResult = await fetchRealRoute(SAMPLE_WAYPOINTS);

    assert.equal(result.status, 'routed');
    assert.equal(result.isNavigable, true);
    assert.equal(result.distanceKm, 2.5);
    assert.equal(result.durationMinutes, 31);
    assert.deepEqual(result.coordinates, [
      [35.6762, 139.6503],
      [35.681, 139.67],
      [35.6895, 139.6917],
    ]);
  });

  it('returns non-navigable "approximate" fallback without walking ETA on HTTP error', async () => {
    globalThis.fetch = async () =>
      new Response('Service Unavailable', { status: 503, statusText: 'Service Unavailable' });

    const result = await fetchRealRoute(SAMPLE_WAYPOINTS);

    assert.equal(result.status, 'approximate');
    assert.equal(result.isNavigable, false);
    assert.equal(result.durationMinutes, null);
    assert.equal(result.distanceKm, 4);
    assert.deepEqual(result.coordinates, [
      [35.6762, 139.6503],
      [35.6895, 139.6917],
    ]);
  });

  it('returns non-navigable "approximate" fallback on network failure', async () => {
    globalThis.fetch = async () => {
      throw new TypeError('Failed to fetch');
    };

    const result = await fetchRealRoute(SAMPLE_WAYPOINTS);

    assert.equal(result.status, 'approximate');
    assert.equal(result.isNavigable, false);
    assert.equal(result.durationMinutes, null);
    assert.deepEqual(result.coordinates, [
      [35.6762, 139.6503],
      [35.6895, 139.6917],
    ]);
  });

  it('falls back to "approximate" when OSRM returns non-Ok code or empty routes', async () => {
    globalThis.fetch = async () =>
      new Response(JSON.stringify({ code: 'NoRoute', routes: [] }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      });

    const result = await fetchRealRoute(SAMPLE_WAYPOINTS);

    assert.equal(result.status, 'approximate');
    assert.equal(result.isNavigable, false);
    assert.equal(result.durationMinutes, null);
  });

  it('returns "insufficient_waypoints" with non-navigable status when fewer than 2 stops exist', async () => {
    const result = await fetchRealRoute([SAMPLE_WAYPOINTS[0]]);

    assert.equal(result.status, 'insufficient_waypoints');
    assert.equal(result.isNavigable, false);
    assert.equal(result.distanceKm, 0);
    assert.equal(result.durationMinutes, null);
  });
});

describe('UI distinction between routed and approximate fallback paths', () => {
  it('uses solid polyline for routed paths and dashed muted styling for approximate fallbacks', () => {
    const routed = getRoutePolylineStyles('routed');
    const approximate = getRoutePolylineStyles('approximate');
    const loading = getRoutePolylineStyles('loading');

    assert.equal(routed.main.dashArray, undefined);
    assert.ok(approximate.main.dashArray, 'approximate fallback should use a dashed polyline');
    assert.ok(loading.main.dashArray, 'loading preview should use a dashed polyline');
    assert.notEqual(approximate.main.color, routed.main.color);
    assert.equal(approximate.glow.opacity, 0);
  });

  it('labels approximate fallback as non-navigable without a walking ETA', () => {
    const routedDisplay = getRouteStatusDisplay(
      {
        status: 'routed',
        isNavigable: true,
        coordinates: [
          [35.6762, 139.6503],
          [35.6895, 139.6917],
        ],
        distanceKm: 2.5,
        durationMinutes: 31,
      },
      false
    );
    const approxDisplay = getRouteStatusDisplay(
      {
        status: 'approximate',
        isNavigable: false,
        coordinates: [
          [35.6762, 139.6503],
          [35.6895, 139.6917],
        ],
        distanceKm: 4,
        durationMinutes: null,
      },
      false
    );

    assert.equal(routedDisplay?.state, 'routed');
    assert.match(routedDisplay?.detail ?? '', /2\.5 km/);
    assert.match(routedDisplay?.detail ?? '', /31 min walk/);

    assert.equal(approxDisplay?.state, 'approximate');
    assert.match(approxDisplay?.label ?? '', /approximate/i);
    assert.match(approxDisplay?.detail ?? '', /not for navigation/i);
    assert.doesNotMatch(approxDisplay?.detail ?? '', /\bmin\b/i);
  });

  it('renders distinct RouteStatusBadge markup for routed vs approximate routes', async () => {
    const server = await createServer({
      root: path.resolve(import.meta.dirname, '..'),
      server: { middlewareMode: true },
      appType: 'custom',
      optimizeDeps: { noDiscovery: true },
    });

    try {
      const mod = await server.ssrLoadModule('/src/components/map/RouteStatusBadge.tsx');
      const RouteStatusBadge = mod.RouteStatusBadge;
      const React = await import('react');

      const approxHtml = renderToStaticMarkup(
        React.createElement(RouteStatusBadge, {
          isLoading: false,
          route: {
            status: 'approximate',
            isNavigable: false,
            coordinates: [
              [35.6762, 139.6503],
              [35.6895, 139.6917],
            ],
            distanceKm: 4,
            durationMinutes: null,
          },
        })
      );

      assert.match(approxHtml, /data-route-status="approximate"/);
      assert.match(approxHtml, /Approximate/i);
      assert.match(approxHtml, /Not a navigable road route|Not for navigation/i);
      assert.doesNotMatch(approxHtml, /min walk/i);

      const routedHtml = renderToStaticMarkup(
        React.createElement(RouteStatusBadge, {
          isLoading: false,
          route: {
            status: 'routed',
            isNavigable: true,
            coordinates: [
              [35.6762, 139.6503],
              [35.6895, 139.6917],
            ],
            distanceKm: 2.5,
            durationMinutes: 31,
          },
        })
      );

      assert.match(routedHtml, /data-route-status="routed"/);
      assert.match(routedHtml, /2\.5 km/);
      assert.match(routedHtml, /31 min walk/);
    } finally {
      await server.close();
    }
  });

  it('keeps cached route state aligned across skip/restore and day switches', () => {
    const routedAB: RouteResult = {
      status: 'routed',
      isNavigable: true,
      coordinates: [
        [35.6762, 139.6503],
        [35.68, 139.67],
        [35.6895, 139.6917],
      ],
      distanceKm: 2.5,
      durationMinutes: 31,
    };
    const keyAB = '35.6762,139.6503;35.6895,139.6917';
    const keyCD = '35.69,139.70;35.70,139.71';
    const cache: Record<string, RouteResult> = { [keyAB]: routedAB };

    assert.deepEqual(deriveActiveRoute(true, keyAB, cache), {
      route: routedAB,
      isLoading: false,
    });
    // Skipping an activity leaving <2 stops hides route without losing A;B cache
    assert.deepEqual(deriveActiveRoute(false, '35.6895,139.6917', cache), {
      route: null,
      isLoading: false,
    });
    // Switching to an uncached route shows loading immediately
    assert.deepEqual(deriveActiveRoute(true, keyCD, cache), {
      route: null,
      isLoading: true,
    });
    // Restoring A;B aligns badge with cached geometry rather than flashing mismatched preview
    assert.deepEqual(deriveActiveRoute(true, keyAB, cache), {
      route: routedAB,
      isLoading: false,
    });
  });

  it('revalidates uncached or approximate routes while reusing confirmed routed results', () => {
    const routed: RouteResult = {
      status: 'routed',
      isNavigable: true,
      coordinates: [
        [35.6762, 139.6503],
        [35.6895, 139.6917],
      ],
      distanceKm: 2.5,
      durationMinutes: 31,
    };
    const approx: RouteResult = {
      status: 'approximate',
      isNavigable: false,
      coordinates: [
        [35.6762, 139.6503],
        [35.6895, 139.6917],
      ],
      distanceKm: 4,
      durationMinutes: null,
    };

    assert.equal(shouldRevalidateRoute(undefined), true);
    assert.equal(shouldRevalidateRoute(approx), true);
    assert.equal(shouldRevalidateRoute(routed), false);
  });
});
