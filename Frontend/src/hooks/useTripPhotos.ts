import { useEffect, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import {
  fetchTripPhotosApi,
  uploadTripPhotoApi,
  uploadTripPhotoFileApi,
  deleteTripPhotoApi,
  fetchProtectedPhotoBlobUrl,
  isProtectedApiPhotoUrl,
} from '../api/photos';
import type { UploadPhotoRequest, UploadPhotoFileRequest } from '../api/photos';

export function useTripPhotosQuery(tripId: number | string | null, enabled = true) {
  return useQuery({
    queryKey: ['tripPhotos', tripId],
    queryFn: () => fetchTripPhotosApi(tripId!),
    enabled: enabled && Boolean(tripId),
    staleTime: 1000 * 60 * 5,
  });
}

export function useUploadPhotoMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ tripId, payload }: { tripId: number | string; payload: UploadPhotoRequest }) =>
      uploadTripPhotoApi(tripId, payload),
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ['tripPhotos', variables.tripId] });
    },
  });
}

export function useUploadPhotoFileMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ tripId, payload }: { tripId: number | string; payload: UploadPhotoFileRequest }) =>
      uploadTripPhotoFileApi(tripId, payload),
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ['tripPhotos', variables.tripId] });
    },
  });
}

export function useDeletePhotoMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ tripId, photoId }: { tripId: number | string; photoId: number | string }) =>
      deleteTripPhotoApi(tripId, photoId),
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ['tripPhotos', variables.tripId] });
    },
  });
}

export function useResolvedPhotoUrl(rawUrl?: string): string {
  const isProtected = Boolean(rawUrl && isProtectedApiPhotoUrl(rawUrl));
  const [blobState, setBlobState] = useState<{ sourceUrl: string; objectUrl: string } | null>(null);

  useEffect(() => {
    if (!rawUrl || !isProtected) {
      return;
    }

    const controller = new AbortController();
    let createdUrl: string | null = null;

    fetchProtectedPhotoBlobUrl(rawUrl, controller.signal)
      .then((objectUrl) => {
        if (controller.signal.aborted) {
          URL.revokeObjectURL(objectUrl);
          return;
        }
        createdUrl = objectUrl;
        setBlobState({ sourceUrl: rawUrl, objectUrl });
      })
      .catch(() => {
        if (!controller.signal.aborted) {
          setBlobState(null);
        }
      });

    return () => {
      controller.abort();
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl);
      }
    };
  }, [rawUrl, isProtected]);

  if (!rawUrl) return '';
  if (!isProtected) return rawUrl;
  return blobState?.sourceUrl === rawUrl ? blobState.objectUrl : '';
}
