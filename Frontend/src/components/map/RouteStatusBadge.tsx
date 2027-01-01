import React from 'react';
import { AlertTriangle, Loader2, Route } from 'lucide-react';
import type { RouteResult } from '../../services/routeService.ts';
import { getRouteStatusDisplay } from './routePresentation.ts';

interface RouteStatusBadgeProps {
  route: RouteResult | null;
  isLoading: boolean;
}

export const RouteStatusBadge: React.FC<RouteStatusBadgeProps> = ({ route, isLoading }) => {
  const display = getRouteStatusDisplay(route, isLoading);
  if (!display) return null;

  const isApprox = display.state === 'approximate';
  const isRouted = display.state === 'routed';

  return (
    <div
      role="status"
      aria-live="polite"
      data-route-status={display.state}
      className={`inline-flex items-center gap-2 px-3 py-1.5 rounded-full backdrop-blur-xl border shadow-md text-[11px] leading-tight transition-all ${
        isApprox
          ? 'bg-[#FDF7ED]/95 border-amber-700/35 text-[#4A443D] shadow-amber-950/10'
          : isRouted
          ? 'bg-[#FAF8F3]/95 border-[#E8E2D5] text-[#2F2A24] shadow-amber-950/5'
          : 'bg-[#FAF8F3]/90 border-[#E8E2D5] text-[#6E665C] shadow-amber-950/5'
      }`}
    >
      <span
        aria-hidden="true"
        className={`w-4 shrink-0 ${
          isRouted
            ? 'border-t-[3px] border-solid border-[#A67C52]'
            : isApprox
            ? 'border-t-2 border-dashed border-[#6E665C]'
            : 'border-t-2 border-dashed border-[#A59E93]'
        }`}
      />

      {isApprox ? (
        <AlertTriangle className="w-3.5 h-3.5 text-amber-700 shrink-0" />
      ) : isRouted ? (
        <Route className="w-3.5 h-3.5 text-[#A67C52] shrink-0" />
      ) : (
        <Loader2 className="w-3.5 h-3.5 text-[#A59E93] animate-spin shrink-0" />
      )}

      <div className="flex items-center gap-1.5 flex-wrap">
        <span className="font-bold">{display.label}</span>
        <span className="opacity-50" aria-hidden="true">•</span>
        <span className={isApprox ? 'text-[#5C5346] font-medium' : 'text-[#6E665C] font-medium'}>
          {display.detail}
        </span>
      </div>
    </div>
  );
};

export default RouteStatusBadge;
