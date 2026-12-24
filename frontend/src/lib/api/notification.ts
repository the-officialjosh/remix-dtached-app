import type { Notification } from '../../types';
import { request } from './client';

export const notificationsApi = {
  list: () =>
    request<Notification[]>('GET', '/notifications'),
  getUnreadCount: () =>
    request<{ count: number }>('GET', '/notifications/unread-count'),
  markRead: (id: number) =>
    request('PUT', `/notifications/${id}/read`),
  markAllRead: () =>
    request('PUT', '/notifications/read-all'),
};
