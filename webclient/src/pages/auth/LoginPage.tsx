import { useSearchParams } from 'react-router-dom';
import { LoginScreen } from '@/features/auth/components/LoginScreen';

const loginReasons: Readonly<Record<string, string>> = {
  'setup-expired': 'Phiên thiết lập đã hết hạn. Vui lòng đăng nhập lại.',
  'session-expired': 'Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại.',
};

export function LoginPage() {
  const [params] = useSearchParams();
  const reason = params.get('reason');
  const message = reason && Object.hasOwn(loginReasons, reason) ? loginReasons[reason] : null;

  return <LoginScreen initialError={message} />;
}
