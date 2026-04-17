import { request } from './client';

export const notificationsApi = {
  list: () =>
    request('GET', '/notifications'),
  getUnreadCount: () =>
    request<{ count: number }>('GET', '/notifications/unread-count'),
  markRead: (id: number) =>
    request('PUT', `/notifications/${id}/read`),
  markAllRead: () =>
    request('PUT', '/notifications/read-all'),
};
