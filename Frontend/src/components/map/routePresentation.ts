import type L from 'leaflet';
import type { RouteResult, RouteStatus } from '../../services/routeService.ts';

export type RouteVisualState = RouteStatus | 'loading';

export interface RoutePolylineStyleSet {
  outerGlow: L.PolylineOptions;
  glow: L.PolylineOptions;
  main: L.PolylineOptions;
}

export interface RouteStatusDisplay {
  state: 'loading' | 'routed' | 'approximate';
  label: string;
  detail: string;
  isNavigable: boolean;
}

/**
 * Returns distinct Leaflet polyline styles so callers never render an unverified
 * straight-line fallback with the same solid road appearance as an OSRM route.
 */
export function getRoutePolylineStyles(state: RouteVisualState): RoutePolylineStyleSet {
  if (state === 'routed') {
    return {
      outerGlow: {
        color: '#FFFFFF',
        weight: 8.0,
        opacity: 0.45,
        lineCap: 'round',
        lineJoin: 'round',
        dashArray: undefined,
      },
      glow: {
        color: '#B07A4F',
        weight: 5.8,
        opacity: 0.35,
        lineCap: 'round',
        lineJoin: 'round',
        dashArray: undefined,
      },
      main: {
        color: '#A67C52',
        weight: 3.7,
        opacity: 0.9,
        lineCap: 'round',
        lineJoin: 'round',
        dashArray: undefined,
      },
    };
  }

  if (state === 'approximate') {
    return {
      outerGlow: {
        color: '#FFFFFF',
        weight: 5.5,
        opacity: 0.28,
        lineCap: 'round',
        lineJoin: 'round',
        dashArray: '6, 8',
      },
      glow: {
        color: '#6E665C',
        weight: 0,
        opacity: 0,
        lineCap: 'round',
        lineJoin: 'round',
        dashArray: '6, 8',
      },
      main: {
        color: '#6E665C',
        weight: 3.0,
        opacity: 0.85,
        lineCap: 'round',
        lineJoin: 'round',
        dashArray: '6, 8',
      },
    };
  }

  return {
    outerGlow: {
      color: '#FFFFFF',
      weight: 5.0,
      opacity: 0.2,
      lineCap: 'round',
      lineJoin: 'round',
      dashArray: '4, 8',
    },
    glow: {
      color: '#A59E93',
      weight: 0,
      opacity: 0,
      lineCap: 'round',
      lineJoin: 'round',
      dashArray: '4, 8',
    },
    main: {
      color: '#A59E93',
      weight: 2.5,
      opacity: 0.65,
      lineCap: 'round',
      lineJoin: 'round',
      dashArray: '4, 8',
    },
  };
}

/**
 * Formats user-facing provenance details for the map badge, withholding walking ETA
 * whenever route geometry is only a straight-line approximation.
 */
export function getRouteStatusDisplay(
  route: RouteResult | null,
  isLoading: boolean
): RouteStatusDisplay | null {
  if (isLoading) {
    return {
      state: 'loading',
      label: 'Checking walking route',
      detail: 'Previewing straight-line connections until road path loads',
      isNavigable: false,
    };
  }

  if (!route || route.status === 'insufficient_waypoints') {
    return null;
  }

  if (route.status === 'routed') {
    return {
      state: 'routed',
      label: 'Walking route',
      detail: `${route.distanceKm} km · ${route.durationMinutes} min walk`,
      isNavigable: true,
    };
  }

  return {
    state: 'approximate',
    label: 'Approximate straight line',
    detail: `~${route.distanceKm} km direct · Road route unavailable (not for navigation)`,
    isNavigable: false,
  };
}

/**
 * Derives badge state for the active waypoint key from cached route outcomes so UI state
 * remains aligned with the cached geometry restored on the map across activity toggles.
 */
export function deriveActiveRoute(
  hasRoutableWaypoints: boolean,
  routeKey: string,
  routeResults: Record<string, RouteResult>
): { route: RouteResult | null; isLoading: boolean } {
  if (!hasRoutableWaypoints) {
    return { route: null, isLoading: false };
  }
  const cached = routeResults[routeKey];
  if (cached) {
    return { route: cached, isLoading: false };
  }
  return { route: null, isLoading: true };
}

/**
 * Reuse confirmed road routes from cache, while allowing approximate fallbacks to
 * revalidate when revisited so the UI can recover from transient OSRM failures.
 */
export function shouldRevalidateRoute(route: RouteResult | undefined): boolean {
  return !route || route.status !== 'routed';
}
