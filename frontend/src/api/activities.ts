import { client } from './client'
import type { Activity, ActivityFilters, ActivityRequest, ActivitySummary, Page } from './types'

export const activitiesApi = {
  list: (filters: ActivityFilters = {}) =>
    client.get<Page<Activity>>('/activities', { params: filters }).then(r => r.data),
  create: (body: ActivityRequest) => client.post<Activity>('/activities', body).then(r => r.data),
  update: (id: number, body: ActivityRequest) => client.put<Activity>(`/activities/${id}`, body).then(r => r.data),
  summary: (filters: ActivityFilters = {}) =>
    client.get<ActivitySummary>('/activities/summary', { params: filters }).then(r => r.data),
  exportCsv: (filters: ActivityFilters = {}) =>
    client.get<Blob>('/activities/export', { params: filters, responseType: 'blob' }).then(r => r.data),
  bulkRemove: (ids: number[]) =>
    client.post<{ deleted: number }>('/activities/bulk-delete', { ids }).then(r => r.data.deleted),
  remove: (id: number) => client.delete<void>(`/activities/${id}`).then(() => undefined),
}
