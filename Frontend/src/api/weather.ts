import { apiClient } from '../services/axios';
import type { WeatherForecastDto } from '../types/dto';
import type { WeatherInfo } from '../types/travel';

export async function fetchTripWeatherApi(tripId: number | string): Promise<WeatherForecastDto[]> {
  try {
    const response = await apiClient.get<WeatherForecastDto[]>(`/api/trips/${tripId}/weather`);
    return response.data;
  } catch {
    console.warn(`Weather API call failed for trip ${tripId}; weather forecast is unavailable.`);
    return [];
  }
}

function unavailableLabel(reason?: string | null): string {
  switch (reason) {
    case 'out_of_range':
      return 'Forecast unavailable (outside 10-day window)';
    case 'missing_api_key':
      return 'Forecast unavailable (not configured)';
    case 'provider_error':
      return 'Forecast unavailable (provider error)';
    default:
      return 'Forecast unavailable';
  }
}

export function transformForecastToWeatherInfo(forecasts: WeatherForecastDto[]): WeatherInfo {
  if (!forecasts || forecasts.length === 0) {
    return {
      temperature: 'N/A',
      condition: 'Forecast unavailable',
      rainProbability: 'Unavailable',
      aiRecommendation: '',
      icon: 'unavailable',
      isFallback: true,
      fallbackReason: null,
    };
  }

  const today = forecasts[0];
  const missingTemps = today.minTemperature == null || today.maxTemperature == null;
  if (today.isFallback || today.source === 'fallback' || missingTemps) {
    return {
      temperature: 'N/A',
      condition: unavailableLabel(today.fallbackReason),
      rainProbability: 'Unavailable',
      aiRecommendation: '',
      icon: 'unavailable',
      isFallback: true,
      fallbackReason: today.fallbackReason ?? null,
    };
  }

  const avgTemp = Math.round(((today.minTemperature as number) + (today.maxTemperature as number)) / 2);
  const condition = today.condition || 'Forecast available';
  const rainProb = today.chanceOfRain != null ? `${today.chanceOfRain}% Rain` : 'Rain chance unavailable';

  let aiRec = `Pleasant conditions around ${avgTemp}°C. Perfect weather for exploration.`;
  if ((today.chanceOfRain ?? 0) > 50) {
    aiRec = 'High chance of rain today. Indoor attractions & covered venues recommended.';
  } else if (avgTemp > 28) {
    aiRec = 'Warm & sunny! Stay hydrated and enjoy shaded parks or indoor spots.';
  }

  let icon = 'partly-cloudy';
  const condLower = condition.toLowerCase();
  if (condLower.includes('rain') || condLower.includes('shower') || condLower.includes('drizzle')) {
    icon = 'rainy';
  } else if (condLower.includes('sun') || condLower.includes('clear')) {
    icon = 'sunny';
  }

  return {
    temperature: `${avgTemp}°C`,
    condition,
    rainProbability: rainProb,
    aiRecommendation: aiRec,
    icon,
    isFallback: false,
    fallbackReason: null,
  };
}
