import { jsPDF } from 'jspdf';
import type { ActivityResponse, ItineraryResponse, TripResponse } from '../types/dto';

const COLORS = {
  forest: [27, 48, 34] as const, // #1B3022
  sage: [143, 168, 142] as const, // #8FA88E
  gold: [193, 154, 107] as const, // #C19A6B
  linen: [250, 248, 243] as const, // #FAF8F3
  border: [232, 226, 213] as const, // #E8E2D5
  ink: [36, 41, 36] as const, // #242924
  muted: [110, 102, 92] as const, // #6E665C
  white: [255, 255, 255] as const,
};

const PAGE_WIDTH = 210; // A4 mm
const PAGE_HEIGHT = 297; // A4 mm
const MARGIN = 16;
const CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2;
const FOOTER_HEIGHT = 14;
const MAX_Y = PAGE_HEIGHT - MARGIN - FOOTER_HEIGHT;

function sanitizeFilenameSegment(value: string): string {
  const cleaned = value
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '');
  return cleaned || 'trip';
}

function formatTime(time?: string): string | null {
  if (!time || !time.trim()) return null;
  const trimmed = time.trim();
  return /^\d{2}:\d{2}:\d{2}/.test(trimmed) ? trimmed.substring(0, 5) : trimmed;
}

function formatTimeRange(startTime?: string, endTime?: string): string | null {
  const start = formatTime(startTime);
  const end = formatTime(endTime);
  if (start && end) return `${start} - ${end}`;
  return start || end || null;
}

function formatAmount(amount?: number, currency?: string): string | null {
  if (typeof amount !== 'number' || Number.isNaN(amount)) return null;
  const formatted = amount.toLocaleString('en-US', {
    minimumFractionDigits: amount % 1 === 0 ? 0 : 2,
    maximumFractionDigits: 2,
  });
  return currency && currency.trim() ? `${currency.trim()} ${formatted}` : `$${formatted}`;
}

function formatDateRange(startDate?: string, endDate?: string): string | null {
  const start = startDate?.trim();
  const end = endDate?.trim();
  if (start && end) return start === end ? start : `${start} to ${end}`;
  return start || end || null;
}

function formatActivityCategory(category?: string): string | null {
  if (!category || !category.trim()) return null;
  return category.trim().charAt(0).toUpperCase() + category.trim().slice(1);
}

function normalizeLineBreaks(text: string): string {
  return text.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
}

export function exportItineraryToPdf(trip: TripResponse, itinerary: ItineraryResponse): void {
  const doc = new jsPDF({
    orientation: 'portrait',
    unit: 'mm',
    format: 'a4',
  });

  let y = MARGIN;

  const ensureSpace = (requiredHeight: number) => {
    if (y + requiredHeight > MAX_Y) {
      doc.addPage();
      y = MARGIN;
    }
  };

  const writeWrappedText = (
    text: string,
    x: number,
    maxWidth: number,
    fontSize: number,
    lineHeight: number,
    color: readonly [number, number, number],
    fontStyle: 'normal' | 'bold' | 'italic' = 'normal'
  ) => {
    doc.setFont('helvetica', fontStyle);
    doc.setFontSize(fontSize);
    doc.setTextColor(color[0], color[1], color[2]);

    const paragraphs = normalizeLineBreaks(text).split('\n');
    for (const paragraph of paragraphs) {
      const trimmed = paragraph.trim();
      if (!trimmed) {
        ensureSpace(lineHeight * 0.6);
        y += lineHeight * 0.6;
        continue;
      }

      const lines = doc.splitTextToSize(trimmed, maxWidth) as string[];
      for (const line of lines) {
        ensureSpace(lineHeight);
        doc.text(line, x, y);
        y += lineHeight;
      }
    }
  };

  // --- Header Banner ---
  const destination = trip.destination?.trim() || 'Travel Itinerary';
  const title = trip.title?.trim();

  doc.setFillColor(COLORS.forest[0], COLORS.forest[1], COLORS.forest[2]);
  doc.rect(0, 0, PAGE_WIDTH, 34, 'F');

  doc.setFont('helvetica', 'bold');
  doc.setFontSize(9);
  doc.setTextColor(COLORS.sage[0], COLORS.sage[1], COLORS.sage[2]);
  doc.text('VOYAGER TRAVEL ITINERARY', MARGIN, 12);

  doc.setFont('helvetica', 'bold');
  doc.setFontSize(20);
  doc.setTextColor(COLORS.white[0], COLORS.white[1], COLORS.white[2]);
  const destLines = doc.splitTextToSize(destination, CONTENT_WIDTH) as string[];
  doc.text(destLines[0], MARGIN, 23);

  doc.setDrawColor(COLORS.gold[0], COLORS.gold[1], COLORS.gold[2]);
  doc.setLineWidth(0.8);
  doc.line(MARGIN, 29, MARGIN + 26, 29);

  y = 44;

  // --- Trip Summary Details ---
  if (title && title.toLowerCase() !== destination.toLowerCase()) {
    writeWrappedText(title, MARGIN, CONTENT_WIDTH, 13, 6, COLORS.ink, 'bold');
    y += 2;
  }

  const metaItems: Array<{ label: string; value: string }> = [];
  const dateRange = formatDateRange(trip.startDate, trip.endDate);
  if (dateRange) {
    metaItems.push({ label: 'Dates', value: dateRange });
  }
  if (trip.travelStyle?.trim()) {
    metaItems.push({ label: 'Travel Style', value: trip.travelStyle.trim() });
  }
  const budgetText = formatAmount(trip.budget, trip.currency);
  if (budgetText) {
    metaItems.push({ label: 'Budget', value: budgetText });
  }
  if (itinerary.days?.length) {
    metaItems.push({
      label: 'Duration',
      value: `${itinerary.days.length} ${itinerary.days.length === 1 ? 'Day' : 'Days'}`,
    });
  }

  if (metaItems.length > 0) {
    const colCount = 2;
    const colWidth = (CONTENT_WIDTH - 10) / colCount;
    const rows = Math.ceil(metaItems.length / colCount);
    const boxHeight = rows * 11 + 6;

    ensureSpace(boxHeight + 4);
    doc.setFillColor(COLORS.linen[0], COLORS.linen[1], COLORS.linen[2]);
    doc.setDrawColor(COLORS.border[0], COLORS.border[1], COLORS.border[2]);
    doc.setLineWidth(0.3);
    doc.roundedRect(MARGIN, y, CONTENT_WIDTH, boxHeight, 2.5, 2.5, 'FD');

    metaItems.forEach((item, index) => {
      const col = index % colCount;
      const row = Math.floor(index / colCount);
      const cellX = MARGIN + 5 + col * (colWidth + 4);
      const cellY = y + 6 + row * 11;

      doc.setFont('helvetica', 'bold');
      doc.setFontSize(7.5);
      doc.setTextColor(COLORS.muted[0], COLORS.muted[1], COLORS.muted[2]);
      doc.text(item.label.toUpperCase(), cellX, cellY);

      doc.setFont('helvetica', 'bold');
      doc.setFontSize(10);
      doc.setTextColor(COLORS.ink[0], COLORS.ink[1], COLORS.ink[2]);
      const valLines = doc.splitTextToSize(item.value, colWidth - 2) as string[];
      doc.text(valLines[0], cellX, cellY + 4.5);
    });

    y += boxHeight + 6;
  }

  if (trip.description?.trim()) {
    writeWrappedText(trip.description.trim(), MARGIN, CONTENT_WIDTH, 9.5, 4.8, COLORS.muted, 'normal');
    y += 4;
  }

  if (itinerary.modificationSummary?.trim()) {
    writeWrappedText(
      `Summary: ${itinerary.modificationSummary.trim()}`,
      MARGIN,
      CONTENT_WIDTH,
      8.5,
      4.2,
      COLORS.muted,
      'italic'
    );
    y += 4;
  }

  // --- Day-wise Itinerary ---
  const sortedDays = [...(itinerary.days || [])].sort(
    (a, b) => (a.dayNumber || 0) - (b.dayNumber || 0)
  );

  if (sortedDays.length === 0) {
    ensureSpace(12);
    writeWrappedText(
      'No itinerary days are available for this trip.',
      MARGIN,
      CONTENT_WIDTH,
      10,
      5,
      COLORS.muted,
      'italic'
    );
  } else {
    sortedDays.forEach((day, dayIndex) => {
      if (dayIndex > 0) {
        y += 4;
      }

      // Reserve enough room so the day header is not orphaned at the bottom of a page
      ensureSpace(22);

      // Day Header Bar
      doc.setFillColor(COLORS.linen[0], COLORS.linen[1], COLORS.linen[2]);
      doc.setDrawColor(COLORS.gold[0], COLORS.gold[1], COLORS.gold[2]);
      doc.setLineWidth(0.7);
      doc.rect(MARGIN, y, CONTENT_WIDTH, 9, 'F');
      doc.line(MARGIN, y, MARGIN, y + 9);

      const dayHeadingParts = [`Day ${day.dayNumber || dayIndex + 1}`];
      if (day.date?.trim()) {
        dayHeadingParts.push(day.date.trim());
      }
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(11.5);
      doc.setTextColor(COLORS.forest[0], COLORS.forest[1], COLORS.forest[2]);
      doc.text(dayHeadingParts.join('  •  '), MARGIN + 4, y + 6.2);

      y += 13;

      if (day.summary?.trim()) {
        writeWrappedText(day.summary.trim(), MARGIN + 2, CONTENT_WIDTH - 4, 10, 4.8, COLORS.ink, 'bold');
        y += 1.5;
      }

      if (day.notes?.trim()) {
        writeWrappedText(
          `Notes: ${day.notes.trim()}`,
          MARGIN + 2,
          CONTENT_WIDTH - 4,
          8.8,
          4.4,
          COLORS.muted,
          'italic'
        );
        y += 2;
      }

      const activities: ActivityResponse[] = day.activities || [];
      if (activities.length === 0) {
        writeWrappedText(
          'No activities scheduled for this day.',
          MARGIN + 4,
          CONTENT_WIDTH - 6,
          9,
          4.5,
          COLORS.muted,
          'italic'
        );
        y += 3;
        return;
      }

      activities.forEach((act, actIndex) => {
        // Prevent activity title from appearing alone at page bottom
        ensureSpace(14);

        const timeRange = formatTimeRange(act.startTime, act.endTime);
        const category = formatActivityCategory(act.category);
        const costText = formatAmount(act.estimatedCost, trip.currency);

        const detailsLineParts: string[] = [];
        if (timeRange) detailsLineParts.push(timeRange);
        if (category) detailsLineParts.push(category);
        if (costText) detailsLineParts.push(`Est. Cost: ${costText}`);

        // Accent bullet
        doc.setFillColor(COLORS.gold[0], COLORS.gold[1], COLORS.gold[2]);
        doc.circle(MARGIN + 3, y - 1.1, 1.1, 'F');

        const activityTitle = act.title?.trim() || `Activity ${actIndex + 1}`;
        writeWrappedText(
          activityTitle,
          MARGIN + 7,
          CONTENT_WIDTH - 7,
          10.5,
          4.8,
          COLORS.ink,
          'bold'
        );

        if (detailsLineParts.length > 0) {
          writeWrappedText(
            detailsLineParts.join('  |  '),
            MARGIN + 7,
            CONTENT_WIDTH - 7,
            8.5,
            4.2,
            COLORS.forest,
            'normal'
          );
        }

        if (act.description?.trim()) {
          y += 0.8;
          writeWrappedText(
            act.description.trim(),
            MARGIN + 7,
            CONTENT_WIDTH - 7,
            9,
            4.4,
            COLORS.muted,
            'normal'
          );
        }

        if (actIndex < activities.length - 1) {
          y += 2;
          ensureSpace(4);
          doc.setDrawColor(COLORS.border[0], COLORS.border[1], COLORS.border[2]);
          doc.setLineWidth(0.25);
          doc.line(MARGIN + 7, y, PAGE_WIDTH - MARGIN, y);
          y += 4;
        } else {
          y += 4;
        }
      });
    });
  }

  // --- Footer on Every Page ---
  const totalPages = doc.getNumberOfPages();
  const exportedAt = new Date().toLocaleString();

  for (let page = 1; page <= totalPages; page++) {
    doc.setPage(page);
    const footerY = PAGE_HEIGHT - MARGIN + 2;

    doc.setDrawColor(COLORS.border[0], COLORS.border[1], COLORS.border[2]);
    doc.setLineWidth(0.3);
    doc.line(MARGIN, footerY - 6, PAGE_WIDTH - MARGIN, footerY - 6);

    doc.setFont('helvetica', 'normal');
    doc.setFontSize(8);
    doc.setTextColor(COLORS.muted[0], COLORS.muted[1], COLORS.muted[2]);
    doc.text(`Generated by Voyager on ${exportedAt}`, MARGIN, footerY);
    doc.text(`Page ${page} of ${totalPages}`, PAGE_WIDTH - MARGIN, footerY, {
      align: 'right',
    });
  }

  const filename = `voyager-${sanitizeFilenameSegment(destination)}-itinerary.pdf`;
  doc.save(filename);
}
