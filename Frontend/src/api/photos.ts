import { apiClient, API_BASE_URL } from '../services/axios';

export interface TripPhotoDto {
  id: number;
  tripId: number;
  url: string;
  title: string;
  locationName: string;
  uploadedAt: string;
}

export interface UploadPhotoRequest {
  url: string;
  title?: string;
  locationName?: string;
}

export interface UploadPhotoFileRequest {
  file: File;
  title?: string;
  locationName?: string;
}

export function isProtectedApiPhotoUrl(url: string): boolean {
  return url.startsWith('/api/') || url.startsWith(`${API_BASE_URL}/api/`);
}

export async function fetchProtectedPhotoBlobUrl(url: string, signal?: AbortSignal): Promise<string> {
  const path = url.startsWith(API_BASE_URL) ? url.slice(API_BASE_URL.length) : url;
  const response = await apiClient.get<Blob>(path, {
    responseType: 'blob',
    signal,
  });
  return URL.createObjectURL(response.data);
}

export async function fetchTripPhotosApi(tripId: number | string): Promise<TripPhotoDto[]> {
  const response = await apiClient.get<TripPhotoDto[]>(`/api/trips/${tripId}/photos`);
  return response.data;
}

export async function uploadTripPhotoApi(
  tripId: number | string,
  payload: UploadPhotoRequest
): Promise<TripPhotoDto> {
  const response = await apiClient.post<TripPhotoDto>(`/api/trips/${tripId}/photos`, payload);
  return response.data;
}

export async function uploadTripPhotoFileApi(
  tripId: number | string,
  payload: UploadPhotoFileRequest
): Promise<TripPhotoDto> {
  const formData = new FormData();
  formData.append('file', payload.file);
  if (payload.title) {
    formData.append('title', payload.title);
  }
  if (payload.locationName) {
    formData.append('locationName', payload.locationName);
  }
  const response = await apiClient.post<TripPhotoDto>(`/api/trips/${tripId}/photos/upload`, formData);
  return response.data;
}

export async function deleteTripPhotoApi(
  tripId: number | string,
  photoId: number | string
): Promise<void> {
  await apiClient.delete(`/api/trips/${tripId}/photos/${photoId}`);
}
