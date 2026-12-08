import jsonServerProvider from 'ra-data-json-server';
import type { DataProvider } from 'react-admin';
import { API_URL, httpClient } from './api';

const ADMIN_URL = `${API_URL}/admin`;
const base = jsonServerProvider(ADMIN_URL, httpClient);

/**
 * Lists use json-server paging (_start, _end, _sort, _order, X-Total-Count), which the
 * backend speaks. Only places can be updated, with PATCH and just the price fields.
 */
export const dataProvider: DataProvider = {
  ...base,
  async update(resource, params) {
    const { priceMin, priceMax, priceProvider } = params.data;
    const { json } = await httpClient(`${ADMIN_URL}/${resource}/${params.id}`, {
      method: 'PATCH',
      body: JSON.stringify({ priceMin, priceMax, priceProvider }),
    });
    return { data: json };
  },
};

/** DELETE /admin/places/:id/price: the app goes back to Google's price or the estimate. */
export async function removePublishedPrice(id: number | string) {
  const { json } = await httpClient(`${ADMIN_URL}/places/${id}/price`, {
    method: 'DELETE',
  });
  return json;
}

export interface Stats {
  users: number;
  trips: number;
  places: number;
  plannedTrips: number;
  topWanted: { id: number; name: string | null; wantCount: number }[];
  newUsers: { date: string; count: number }[];
}

export async function fetchStats(): Promise<Stats> {
  const { json } = await httpClient(`${ADMIN_URL}/stats`);
  return json as Stats;
}
