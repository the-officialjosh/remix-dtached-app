// Admin venue + venue-scoped field types — mirrors backend
// VenueResponse / FieldVenueResponse and request DTOs under
// backend/src/main/java/com/dtached/event/api. Tournament v2 — A.8 (#730).

export type FieldCondition = 'EXCELLENT' | 'GOOD' | 'FAIR' | 'POOR';

export interface Venue {
  id: number;
  name: string;
  location: string | null;
  capacity: number | null;
  amenities: Record<string, boolean> | null;
  fieldCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface VenueCreateInput {
  name: string;
  location?: string;
  capacity?: number;
  amenities?: Record<string, boolean>;
}

export type VenueUpdateInput = VenueCreateInput;

export interface VenueField {
  id: number;
  venueId: number | null;
  name: string;
  fieldNumber: number | null;
  fieldCondition: FieldCondition | null;
  weatherTempCelsius: number | null;
  weatherHumidityPct: number | null;
  lastConditionUpdateAt: string | null;
  capacity: number | null;
  surfaceType: string | null;
  status: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface VenueFieldCreateInput {
  venueId: number;
  name: string;
  fieldNumber?: number;
  fieldCondition?: FieldCondition;
  capacity?: number;
  surfaceType?: string;
}

export interface VenueFieldUpdateInput {
  name?: string;
  fieldNumber?: number;
  fieldCondition?: FieldCondition;
  capacity?: number;
  surfaceType?: string;
  weatherTempCelsius?: number;
  weatherHumidityPct?: number;
}

export interface FieldBulkConditionInput {
  fieldIds: number[];
  condition: FieldCondition;
  weatherTempCelsius?: number;
  weatherHumidityPct?: number;
  reason?: string;
}
