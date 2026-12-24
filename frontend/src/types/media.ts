/** Matches MediaDTO.java */
export interface Media {
  id: number;
  playerId?: number;
  teamId?: number;
  url: string;
  type: 'photo' | 'video';
  isPremium: boolean;
}

export interface MediaItem {
  id: number;
  url: string;
  type: string;
  caption?: string;
  eventId?: number;
  eventName?: string;
  playerId?: number;
  teamId?: number;
  isPremium?: boolean;
  uploadedAt?: string;
}

export interface MediaAlbum {
  eventId: number;
  eventName: string;
  eventBannerUrl?: string;
  mediaCount: number;
  photos: MediaItem[];
}

export type MediaVisibility = 'DRAFT' | 'PUBLIC' | 'UNLISTED';

export interface AdminMediaItem {
  id: number;
  url: string;
  caption?: string;
  album?: string;
  tags?: string;
  eventId?: number;
  eventName?: string;
  createdAt?: string;
  visibility?: MediaVisibility;
  publishedAt?: string;
}
