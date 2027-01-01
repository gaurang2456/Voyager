import React, { useEffect, useMemo, useRef, useState } from 'react';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useTravelStore } from '../../store/useTravelStore';
import { useAuthStore } from '../../store/useAuthStore';
import { useThemeStore } from '../../store/useThemeStore';
import { useMyTripsQuery } from '../../hooks/useTrips';
import { useItineraryQuery } from '../../hooks/useItinerary';
import { transformItineraryResponseToDays } from '../../api/itinerary';
import { fetchRealRoute, type RouteResult } from '../../services/routeService.ts';
import {
  deriveActiveRoute,
  getRoutePolylineStyles,
  shouldRevalidateRoute,
} from './routePresentation.ts';
import { RouteStatusBadge } from './RouteStatusBadge';
import { getMapTileUrl, getMapTileOptions } from '../../utils/mapTiles';
import type { ActivityCategory, Activity } from '../../types/travel';

const getCategoryColor = (category: ActivityCategory) => {
  switch (category) {
    case 'sightseeing':
      return { bg: '#C19A6B', text: '#ffffff' };
    case 'food':
      return { bg: '#6B8E23', text: '#ffffff' };
    case 'shopping':
      return { bg: '#8E2A59', text: '#ffffff' };
    case 'hotel':
      return { bg: '#D97724', text: '#ffffff' };
  }
};

const getCategoryBadgeSvg = (category: ActivityCategory) => {
  switch (category) {
    case 'sightseeing':
      return '<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5"/></svg>';
    case 'food':
      return '<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M18 8h1a4 4 0 0 1 0 8h-1M2 8h16v9a4 4 0 0 1-4 4H6a4 4 0 0 1-4-4V8zM6 1v3M10 1v3M14 1v3"/></svg>';
    case 'shopping':
      return '<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4zM3 6h18M16 10a4 4 0 0 1-8 0"/></svg>';
    case 'hotel':
      return '<svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M2 20h20M4 20V4a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v16M9 6h6M9 10h6M9 14h6"/></svg>';
  }
};

interface PositionedActivity {
  activity: Activity;
  renderLat: number;
  renderLng: number;
  isOffset: boolean;
}

function calculateDeconflictedPositions(activities: Activity[]): PositionedActivity[] {
  const result: PositionedActivity[] = [];
  const processed = new Set<string>();

  for (let i = 0; i < activities.length; i++) {
    const act = activities[i];
    if (processed.has(act.id)) continue;

    const cluster: Activity[] = [act];
    processed.add(act.id);

    for (let j = i + 1; j < activities.length; j++) {
      const other = activities[j];
      if (processed.has(other.id)) continue;
      const dLat = Math.abs(act.lat - other.lat);
      const dLng = Math.abs(act.lng - other.lng);
      if (dLat < 0.002 && dLng < 0.002) {
        cluster.push(other);
        processed.add(other.id);
      }
    }

    if (cluster.length === 1) {
      result.push({
        activity: act,
        renderLat: act.lat,
        renderLng: act.lng,
        isOffset: false,
      });
    } else {
      const radius = 0.0012;
      cluster.forEach((item, idx) => {
        const angle = (2 * Math.PI * idx) / cluster.length - Math.PI / 2;
        result.push({
          activity: item,
          renderLat: item.lat + radius * Math.sin(angle),
          renderLng: item.lng + radius * Math.cos(angle),
          isOffset: true,
        });
      });
    }
  }

  return result;
}

function createMarkerHtml(
  act: Activity,
  isCompleted: boolean,
  isSkipped: boolean,
  isCurrent: boolean,
  isHovered: boolean,
  iconSvg: string
): string {
  if (isCompleted) {
    return `
      <div class="group relative flex flex-col items-center cursor-pointer transition-all duration-300 transform ${
        isHovered ? 'scale-110 opacity-100' : 'opacity-85'
      }">
        <div class="flex items-center gap-1 px-2 py-0.5 rounded-full bg-[#5FAF8D] text-white font-extrabold text-[10px] shadow-sm border border-white">
          <svg width="10" height="10" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="20 6 9 17 4 12"/></svg>
          <span>${act.time}</span>
        </div>
        <div class="w-1.5 h-1.5 rotate-45 -mt-1 bg-[#5FAF8D]"></div>
      </div>
    `;
  }

  if (isSkipped) {
    return `
      <div class="group relative flex flex-col items-center cursor-pointer transition-all duration-300 opacity-50 hover:opacity-90 ${
        isHovered ? 'scale-105' : ''
      }">
        <div class="flex items-center gap-1 px-2 py-0.5 rounded-full bg-stone-300 text-stone-700 font-bold text-[10px] shadow-2xs border border-stone-400 line-through">
          <span>${act.time} (Skipped)</span>
        </div>
        <div class="w-1.5 h-1.5 rotate-45 -mt-1 bg-stone-300"></div>
      </div>
    `;
  }

  if (isCurrent) {
    return `
      <div class="group relative flex flex-col items-center cursor-pointer transition-all duration-300 transform scale-110 z-50">
        <div class="absolute -inset-2 rounded-full animate-ping opacity-40" style="background-color: #F8ECC9"></div>
        
        <div class="relative flex items-center gap-1.5 px-2.5 py-1 rounded-full shadow-md border text-xs font-extrabold transition-all duration-200"
             style="background-color: #F8ECC9; color: #2F2A24; border-color: #EAD9B8">
          <span class="flex items-center justify-center w-4 h-4 rounded-full text-[10px] font-black bg-[#C19A6B] text-white">
            ${act.order}
          </span>
          <span class="text-[11px] font-bold">${act.time}</span>
          <span class="opacity-90">${iconSvg}</span>
        </div>

        ${
          act.priority === 'high'
            ? `<div class="w-2 h-2 rounded-full bg-rose-500 ring-2 ring-white shadow-xs -mt-1 z-10"></div>`
            : ''
        }

        <div class="w-2 h-2 rotate-45 -mt-1 shadow-sm" style="background-color: #F8ECC9"></div>
      </div>
    `;
  }

  return `
    <div class="group relative flex flex-col items-center cursor-pointer transition-all duration-300 transform ${
      isHovered ? 'scale-110' : ''
    }">
      <div class="flex items-center gap-1.5 px-2.5 py-1 rounded-full shadow-md border text-xs font-bold transition-all duration-200"
           style="background-color: #F8ECC9; color: #2F2A24; border-color: #EAD9B8">
        <span class="w-3.5 h-3.5 rounded-full flex items-center justify-center text-[10px] font-extrabold text-white bg-[#C19A6B]">
          ${act.order}
        </span>
        <span class="text-[11px] font-bold">${act.title}</span>
      </div>
      <div class="w-2 h-2 rotate-45 -mt-1 shadow-sm" style="background-color: #F8ECC9"></div>
    </div>
  `;
}

export const MapView: React.FC = () => {
  const mapContainerRef = useRef<HTMLDivElement>(null);
  const mapRef = useRef<L.Map | null>(null);
  const markersRef = useRef<{ [id: string]: L.Marker }>({});
  const activePolylinesRef = useRef<L.Polyline[]>([]);
  const connectorLinesRef = useRef<L.Polyline[]>([]);
  const tileLayerRef = useRef<L.TileLayer | null>(null);
  const userHasZoomedRef = useRef<boolean>(false);
  const routeCacheRef = useRef<Map<string, RouteResult>>(new Map());
  const [routeResults, setRouteResults] = useState<Record<string, RouteResult>>({});

  const {
    activeTripId,
    activeDayNumber,
    selectedActivityId,
    setSelectedActivity,
    hoveredActivityId,
    setHoveredActivity,
    filterCategory,
    completedActivityIds,
    skippedActivityIds,
  } = useTravelStore();

  const { token } = useAuthStore();
  const { theme } = useThemeStore();

  // Fetch active trip and itinerary via React Query
  const { data: myTrips = [] } = useMyTripsQuery(Boolean(token));
  const activeTrip = myTrips.find((t) => String(t.id) === String(activeTripId));
  const numericTripId = activeTrip ? Number(activeTrip.id) : null;

  const { data: itineraryData } = useItineraryQuery(numericTripId, Boolean(token && numericTripId));
  const days = useMemo(
    () => (itineraryData ? transformItineraryResponseToDays(itineraryData) : []),
    [itineraryData]
  );

  // Strictly select ONLY current active day's activities
  const currentDay = days.find((d) => d.dayNumber === activeDayNumber) || days[0];

  const activities = useMemo(() => {
    const rawActivities = currentDay?.activities || [];
    return filterCategory === 'all'
      ? rawActivities
      : rawActivities.filter((a) => a.category === filterCategory);
  }, [currentDay, filterCategory]);

  const activeWaypoints = useMemo(
    () =>
      activities
        .filter((a) => !(completedActivityIds[a.id] || skippedActivityIds[a.id]))
        .map((a) => ({ lat: a.lat, lng: a.lng })),
    [activities, completedActivityIds, skippedActivityIds]
  );

  const routeKey = useMemo(
    () => activeWaypoints.map((w) => `${w.lat},${w.lng}`).join(';'),
    [activeWaypoints]
  );

  const hasRoutableWaypoints = activeWaypoints.length > 1;
  const { route: activeRoute, isLoading: isRouteLoading } = deriveActiveRoute(
    hasRoutableWaypoints,
    routeKey,
    routeResults
  );

  // Initialize Leaflet Map immediately on render
  useEffect(() => {
    if (!mapContainerRef.current || mapRef.current) return;

    const map = L.map(mapContainerRef.current, {
      center: [35.6764, 139.6993],
      zoom: 13,
      zoomControl: false,
      attributionControl: false,
    });

    const initialTileUrl = getMapTileUrl(useThemeStore.getState().theme, 'voyager');

    const tileLayer = L.tileLayer(initialTileUrl, getMapTileOptions()).addTo(map);

    tileLayerRef.current = tileLayer;

    L.control.zoom({ position: 'bottomright' }).addTo(map);

    // Track user manual zoom/pan so auto camera flight doesn't override manual zoom
    map.on('zoomstart dragstart touchstart', (e: L.LeafletEvent & { originalEvent?: unknown }) => {
      if (e.originalEvent) {
        userHasZoomedRef.current = true;
      }
    });

    mapRef.current = map;

    return () => {
      map.remove();
      mapRef.current = null;
      tileLayerRef.current = null;
    };
  }, []);

  // Handle Dynamic Theme Switching for Map Tiles
  useEffect(() => {
    if (!mapRef.current || !tileLayerRef.current) return;
    const newTileUrl = getMapTileUrl(theme, 'voyager');
    tileLayerRef.current.setUrl(newTileUrl);
  }, [theme]);

  // Center map on active trip destination when itinerary activities aren't loaded yet
  useEffect(() => {
    const map = mapRef.current;
    const destination = activeTrip?.destination?.trim();
    if (!map || !destination || activities.length > 0 || userHasZoomedRef.current) return;

    const controller = new AbortController();
    fetch(
      `https://nominatim.openstreetmap.org/search?format=json&limit=1&q=${encodeURIComponent(destination)}`,
      { signal: controller.signal }
    )
      .then((res) => (res.ok ? res.json() : []))
      .then((results: Array<{ lat?: string; lon?: string }>) => {
        if (!mapRef.current || controller.signal.aborted || results.length === 0) return;
        const lat = Number(results[0].lat);
        const lng = Number(results[0].lon);
        if (Number.isFinite(lat) && Number.isFinite(lng)) {
          mapRef.current.flyTo([lat, lng], 12, { duration: 0.7 });
        }
      })
      .catch(() => {
        // Ignore abort/network errors for best-effort destination centering
      });

    return () => controller.abort();
  }, [activeTrip?.destination, activities.length]);

  // Main Effect: Render Markers & Route Polylines for Current Active Day
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;

    let isCancelled = false;
    const controller = new AbortController();

    // 1. Remove all existing markers
    Object.values(markersRef.current).forEach((m) => m.remove());
    markersRef.current = {};

    // 2. Remove all active polylines
    activePolylinesRef.current.forEach((line) => line.remove());
    activePolylinesRef.current = [];

    // 3. Remove connector lines
    connectorLinesRef.current.forEach((line) => line.remove());
    connectorLinesRef.current = [];

    if (activities.length === 0) return;

    const {
      selectedActivityId: initialSelectedId,
      hoveredActivityId: initialHoveredId,
    } = useTravelStore.getState();

    // Compute offset positions to prevent marker overlap
    const positionedActivities = calculateDeconflictedPositions(activities);
    const boundsLatLngs: L.LatLngExpression[] = [];

    positionedActivities.forEach(({ activity: act, renderLat, renderLng, isOffset }) => {
      const isSelected = act.id === initialSelectedId;
      const isHovered = act.id === initialHoveredId;
      const isCompleted = Boolean(completedActivityIds[act.id]);
      const isSkipped = Boolean(skippedActivityIds[act.id]);
      const isCurrent = (act.status === 'current' || isSelected) && !isCompleted && !isSkipped;
      const colors = getCategoryColor(act.category);
      const iconSvg = getCategoryBadgeSvg(act.category);

      boundsLatLngs.push([act.lat, act.lng]);

      if (isOffset) {
        const connector = L.polyline(
          [
            [act.lat, act.lng],
            [renderLat, renderLng],
          ],
          {
            color: colors.bg,
            weight: 1.5,
            dashArray: '3, 3',
            opacity: 0.6,
          }
        ).addTo(map);
        connectorLinesRef.current.push(connector);
      }

      const markerHtml = createMarkerHtml(act, isCompleted, isSkipped, isCurrent, isHovered, iconSvg);
      const customIcon = L.divIcon({
        html: markerHtml,
        className: 'custom-leaflet-marker',
        iconSize: [120, 36],
        iconAnchor: [60, 36],
      });

      const zIndex = isSelected ? 1000 : isCurrent ? 800 : isHovered ? 900 : 500;
      const marker = L.marker([renderLat, renderLng], {
        icon: customIcon,
        zIndexOffset: zIndex,
      }).addTo(map);

      marker.on('click', (e) => {
        L.DomEvent.stopPropagation(e);
        setSelectedActivity(act.id);
        const targetZoom = Math.max(map.getZoom(), 14);
        map.flyTo([act.lat, act.lng], targetZoom, { duration: 0.5, easeLinearity: 0.25 });
      });

      marker.on('mouseover', () => setHoveredActivity(act.id));
      marker.on('mouseout', () => setHoveredActivity(null));

      markersRef.current[act.id] = marker;
    });

    // 4. Render cached route geometry/styles when available, otherwise dashed preview until OSRM resolves
    if (activeWaypoints.length > 1) {
      const syncCoords: [number, number][] = activeWaypoints.map((w) => [w.lat, w.lng]);
      const cachedRoute = routeCacheRef.current.get(routeKey);
      const initialStyles = getRoutePolylineStyles(cachedRoute ? cachedRoute.status : 'loading');
      const initialCoords =
        cachedRoute && cachedRoute.coordinates.length > 0 ? cachedRoute.coordinates : syncCoords;

      const outerGlowPolyline = L.polyline(initialCoords, initialStyles.outerGlow).addTo(map);
      const glowPolyline = L.polyline(initialCoords, initialStyles.glow).addTo(map);
      const mainPolyline = L.polyline(initialCoords, initialStyles.main).addTo(map);

      activePolylinesRef.current.push(outerGlowPolyline, glowPolyline, mainPolyline);

      const syncPolylineTooltip = (status: RouteResult['status']) => {
        if (status === 'approximate') {
          mainPolyline.bindTooltip(
            'Approximate straight-line path (road route unavailable)',
            { sticky: true }
          );
        } else {
          mainPolyline.unbindTooltip();
        }
      };

      if (cachedRoute) {
        syncPolylineTooltip(cachedRoute.status);
      }

      if (shouldRevalidateRoute(cachedRoute)) {
        // 5. Fetch or revalidate OSRM road route and update solid road vs dashed fallback
        fetchRealRoute(activeWaypoints, { signal: controller.signal }).then((routeRes) => {
          if (isCancelled || !mapRef.current) return;

          const nextStyles = getRoutePolylineStyles(routeRes.status);
          outerGlowPolyline.setStyle(nextStyles.outerGlow);
          glowPolyline.setStyle(nextStyles.glow);
          mainPolyline.setStyle(nextStyles.main);

          if (routeRes.coordinates.length > 0) {
            outerGlowPolyline.setLatLngs(routeRes.coordinates);
            glowPolyline.setLatLngs(routeRes.coordinates);
            mainPolyline.setLatLngs(routeRes.coordinates);
          }

          syncPolylineTooltip(routeRes.status);
          routeCacheRef.current.set(routeKey, routeRes);
          setRouteResults((prev) => {
            const existing = prev[routeKey];
            if (
              existing &&
              existing.status === routeRes.status &&
              existing.distanceKm === routeRes.distanceKm &&
              existing.durationMinutes === routeRes.durationMinutes
            ) {
              return prev;
            }
            return { ...prev, [routeKey]: routeRes };
          });
        });
      }
    }

    // Automatically fly camera to fit bounds of selected day's route ONLY IF user hasn't manually zoomed in
    if (boundsLatLngs.length > 0 && !initialSelectedId && !userHasZoomedRef.current) {
      const bounds = L.latLngBounds(boundsLatLngs);
      map.flyToBounds(bounds, { padding: [80, 80], maxZoom: 14, duration: 0.7 });
    }

    return () => {
      isCancelled = true;
      controller.abort();
    };
  }, [activities, activeWaypoints, routeKey, activeDayNumber, completedActivityIds, skippedActivityIds, setSelectedActivity, setHoveredActivity]);

  // Keep existing marker icons and z-index updated on selection/hover without refitting bounds or refetching routes
  useEffect(() => {
    activities.forEach((act) => {
      const marker = markersRef.current[act.id];
      if (!marker) return;

      const isSelected = act.id === selectedActivityId;
      const isHovered = act.id === hoveredActivityId;
      const isCompleted = Boolean(completedActivityIds[act.id]);
      const isSkipped = Boolean(skippedActivityIds[act.id]);
      const isCurrent = (act.status === 'current' || isSelected) && !isCompleted && !isSkipped;
      const iconSvg = getCategoryBadgeSvg(act.category);

      marker.setIcon(
        L.divIcon({
          html: createMarkerHtml(act, isCompleted, isSkipped, isCurrent, isHovered, iconSvg),
          className: 'custom-leaflet-marker',
          iconSize: [120, 36],
          iconAnchor: [60, 36],
        })
      );
      marker.setZIndexOffset(isSelected ? 1000 : isCurrent ? 800 : isHovered ? 900 : 500);
    });
  }, [activities, selectedActivityId, hoveredActivityId, completedActivityIds, skippedActivityIds]);

  // Smooth map flight on activity select
  useEffect(() => {
    if (!selectedActivityId || !mapRef.current) return;
    const selectedAct = activities.find((a) => a.id === selectedActivityId);
    if (selectedAct) {
      const targetZoom = Math.max(mapRef.current.getZoom(), 14);
      mapRef.current.flyTo([selectedAct.lat, selectedAct.lng], targetZoom, {
        duration: 0.5,
        easeLinearity: 0.3,
      });
    }
  }, [selectedActivityId, activities]);

  return (
    <div className="relative w-full h-full min-h-screen">
      <div ref={mapContainerRef} className="absolute inset-0 w-full h-full z-0 bg-slate-100" />
      <div className="absolute bottom-[78px] left-1/2 -translate-x-1/2 z-30 pointer-events-auto max-w-[calc(100%-2rem)]">
        <RouteStatusBadge route={activeRoute} isLoading={isRouteLoading} />
      </div>
    </div>
  );
};

export default MapView;
