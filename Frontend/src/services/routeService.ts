export type RouteStatus = 'routed' | 'approximate' | 'insufficient_waypoints';

export interface Waypoint {
  lat: number;
  lng: number;
}

export interface RouteFetchOptions {
  signal?: AbortSignal;
}

export type RouteResult =
  | {
      status: 'routed';
      isNavigable: true;
      coordinates: [number, number][]; // [lat, lng] array for Leaflet
      distanceKm: number;
      durationMinutes: number;
    }
  | {
      status: 'approximate';
      isNavigable: false;
      coordinates: [number, number][]; // straight-line waypoint coordinates
      distanceKm: number;
      durationMinutes: null;
    }
  | {
      status: 'insufficient_waypoints';
      isNavigable: false;
      coordinates: [number, number][];
      distanceKm: 0;
      durationMinutes: null;
    };

function buildApproximateFallback(waypoints: Waypoint[]): RouteResult {
  let totalDistance = 0;
  for (let i = 0; i < waypoints.length - 1; i++) {
    totalDistance += haversineDistance(waypoints[i], waypoints[i + 1]);
  }

  return {
    status: 'approximate',
    isNavigable: false,
    coordinates: waypoints.map((w) => [w.lat, w.lng]),
    distanceKm: Math.round(totalDistance * 10) / 10,
    durationMinutes: null,
  };
}

/**
 * Fetches real walking route geometry along roads connecting an ordered list of lat/lng
 * coordinates using the OSRM API. When routing fails, returns an explicitly non-navigable
 * straight-line approximate result without an estimated walking ETA.
 */
export async function fetchRealRoute(
  waypoints: Waypoint[],
  options?: RouteFetchOptions
): Promise<RouteResult> {
  if (waypoints.length < 2) {
    return {
      status: 'insufficient_waypoints',
      isNavigable: false,
      coordinates: waypoints.map((w) => [w.lat, w.lng]),
      distanceKm: 0,
      durationMinutes: null,
    };
  }

  // Format: lng,lat;lng,lat
  const coordString = waypoints.map((w) => `${w.lng},${w.lat}`).join(';');
  const url = `https://router.project-osrm.org/route/v1/foot/${coordString}?overview=full&geometries=geojson`;

  try {
    const response = await fetch(url, { signal: options?.signal });
    if (!response.ok) {
      throw new Error(`OSRM API error: ${response.status} ${response.statusText}`.trim());
    }

    const data = await response.json();
    const route = data?.routes?.[0];
    const rawCoords = route?.geometry?.coordinates;

    if (data?.code === 'Ok' && Array.isArray(rawCoords) && rawCoords.length >= 2) {
      // OSRM returns GeoJSON coordinates as [lng, lat]. Leaflet needs [lat, lng].
      const leafletCoords: [number, number][] = [];
      let validCoords = true;
      for (const pair of rawCoords) {
        if (!Array.isArray(pair) || pair.length < 2) {
          validCoords = false;
          break;
        }
        const lng = Number(pair[0]);
        const lat = Number(pair[1]);
        if (!Number.isFinite(lat) || !Number.isFinite(lng)) {
          validCoords = false;
          break;
        }
        leafletCoords.push([lat, lng]);
      }

      if (
        validCoords &&
        Number.isFinite(route.distance) &&
        Number.isFinite(route.duration)
      ) {
        return {
          status: 'routed',
          isNavigable: true,
          coordinates: leafletCoords,
          distanceKm: Math.round((route.distance / 1000) * 10) / 10,
          durationMinutes: Math.round(route.duration / 60),
        };
      }
    }

    console.warn('OSRM returned an unusable route, falling back to straight geometry:', data?.code);
  } catch (error) {
    const isAborted =
      options?.signal?.aborted ||
      (error instanceof Error && error.name === 'AbortError');
    if (!isAborted) {
      console.warn('Failed to fetch OSRM route, falling back to straight geometry:', error);
    }
  }

  return buildApproximateFallback(waypoints);
}

function haversineDistance(p1: Waypoint, p2: Waypoint): number {
  const R = 6371; // Earth radius in km
  const dLat = ((p2.lat - p1.lat) * Math.PI) / 180;
  const dLng = ((p2.lng - p1.lng) * Math.PI) / 180;
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos((p1.lat * Math.PI) / 180) *
      Math.cos((p2.lat * Math.PI) / 180) *
      Math.sin(dLng / 2) *
      Math.sin(dLng / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return R * c;
}
