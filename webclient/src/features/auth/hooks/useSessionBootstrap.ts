import { useEffect, useRef, useState } from 'react';
import { reportApiConnectionFailure } from '@/api/connectivity';
import { queryClient } from '@/lib/queryClient';
import { stompClient } from '@/lib/stompClient';
import { clearFeedSnapshot } from '@/features/feed/services/feedSnapshot';
import { getAccessGatewayError } from '../services/accessSession';
import { restoreWebSession } from '../services/webSession';
import { AUTH_EVENT_KEY, useAuthStore } from '../stores/useAuthStore';

export function useSessionBootstrap(onAuthenticated: () => void) {
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading');
  const [error, setError] = useState('');
  const [attempt, setAttempt] = useState(0);
  const generation = useRef(0);

  useEffect(() => {
    let disposed = false;
    const restore = () => {
      const current = ++generation.current;
      setStatus('loading');
      void restoreWebSession().then((session) => {
        if (disposed || current !== generation.current) return;
        if (session) {
          onAuthenticated();
          // Header/feed reuse the profile already validated during restoration.
          queryClient.setQueryData(['userProfile', 'me'], session.profile);
          useAuthStore.getState().setAuth(session.accessToken, session.user, 'ACCESS', 'ACTIVE', false);
        } else {
          useAuthStore.getState().logout(false);
          void clearFeedSnapshot();
        }
        setStatus('ready');
      }).catch((failure: unknown) => {
        if (disposed || current !== generation.current) return;
        reportApiConnectionFailure(failure);
        setError(getAccessGatewayError(failure)?.message ?? 'Chưa kết nối được với máy chủ. Vui lòng kiểm tra kết nối và thử lại.');
        setStatus('error');
      });
    };
    const onStorage = (event: StorageEvent) => {
      if (event.key !== AUTH_EVENT_KEY || !event.newValue) return;
      let type: unknown;
      try { type = JSON.parse(event.newValue).type; } catch { return; }
      if (type !== 'login' && type !== 'logout') return;
      ++generation.current;
      stompClient.disconnect();
      useAuthStore.getState().logout(false);
      queryClient.clear();
      if (type === 'login') restore();
      else setStatus('ready');
    };
    restore();
    window.addEventListener('storage', onStorage);
    return () => { disposed = true; window.removeEventListener('storage', onStorage); };
  }, [attempt, onAuthenticated]);

  return { status, error, retry: () => setAttempt((value) => value + 1) };
}
