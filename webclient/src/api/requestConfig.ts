import { isAdminHostname, resolveApiBaseUrl } from '@/lib/adminAccess';

export const API_BASE_URL = resolveApiBaseUrl(window.location, import.meta.env.VITE_API_BASE_URL);
export const ACCESS_REQUEST_HEADERS: Record<string, string> = isAdminHostname(window.location.hostname)
    ? { 'X-Requested-With': 'XMLHttpRequest' }
    : {};
