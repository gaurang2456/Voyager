import React, { useState } from 'react';
import { AlertCircle, Download, Loader2 } from 'lucide-react';
import { useAuthStore } from '../../store/useAuthStore';
import { useTravelStore } from '../../store/useTravelStore';
import { useMyTripsQuery } from '../../hooks/useTrips';
import { useItineraryQuery } from '../../hooks/useItinerary';
import { exportItineraryToPdf } from '../../utils/exportItineraryPdf';

export const ExportPdfButton: React.FC = () => {
  const { activeTripId } = useTravelStore();
  const { token } = useAuthStore();

  const { data: myTrips = [], isLoading: isTripsLoading } = useMyTripsQuery(Boolean(token));
  const currentTrip = myTrips.find((t) => String(t.id) === String(activeTripId));

  const numericTripId = currentTrip ? Number(currentTrip.id) : null;
  const { data: itineraryData, isLoading: isItineraryLoading } = useItineraryQuery(
    numericTripId,
    Boolean(token && numericTripId)
  );

  const [isExporting, setIsExporting] = useState(false);
  const [exportError, setExportError] = useState<string | null>(null);

  const hasExportData = Boolean(
    currentTrip && itineraryData && itineraryData.days && itineraryData.days.length > 0
  );
  const isDisabled = isExporting || isTripsLoading || isItineraryLoading || !hasExportData;

  const handleExport = async () => {
    if (isExporting || !currentTrip || !itineraryData || !hasExportData) {
      return;
    }

    setExportError(null);
    setIsExporting(true);

    try {
      // Yield briefly so the loading spinner paints before synchronous PDF generation
      await new Promise((resolve) => setTimeout(resolve, 0));
      exportItineraryToPdf(currentTrip, itineraryData);
    } catch (err) {
      console.error('Failed to export itinerary PDF:', err);
      setExportError(
        err instanceof Error ? err.message : 'Unable to generate PDF. Please try again.'
      );
    } finally {
      setIsExporting(false);
    }
  };

  return (
    <div className="flex flex-col items-end gap-2">
      <button
        type="button"
        onClick={handleExport}
        disabled={isDisabled}
        title={
          hasExportData
            ? 'Export full itinerary as PDF'
            : 'Itinerary data is required to export PDF'
        }
        className="bg-white/90 backdrop-blur-md border border-[#E8E2D5] px-4 py-2 rounded-full font-body-semibold text-xs text-[#2B241E] shadow-md hover:bg-[#f7f3ed] disabled:opacity-50 disabled:cursor-not-allowed flex items-center gap-1.5 cursor-pointer transition-colors"
      >
        {isExporting ? (
          <>
            <Loader2 className="w-3.5 h-3.5 animate-spin text-[#1B3022]" />
            <span>Exporting...</span>
          </>
        ) : (
          <>
            <Download className="w-3.5 h-3.5 text-[#1B3022]" />
            <span>Export PDF</span>
          </>
        )}
      </button>

      {exportError && (
        <div
          role="alert"
          className="bg-[#ffdad6] text-[#93000a] text-[11px] px-3 py-1.5 rounded-xl shadow-md flex items-center gap-1.5 max-w-[240px]"
        >
          <AlertCircle className="w-3.5 h-3.5 shrink-0" />
          <span className="leading-snug">{exportError}</span>
        </div>
      )}
    </div>
  );
};

export default ExportPdfButton;
