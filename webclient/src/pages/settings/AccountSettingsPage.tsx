import { ShieldCheck } from 'lucide-react';
import { AccountSettingsScreen } from '@/features/auth/components/AccountSettingsScreen';

export function AccountSettingsPage() {
  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div>
        <div className="flex items-center gap-2 text-sm font-semibold text-primary">
          <ShieldCheck className="size-4" aria-hidden="true" />
          Trung tâm tài khoản
        </div>
        <h1 className="mt-2 text-2xl font-bold tracking-tight sm:text-3xl">Cài đặt & bảo mật</h1>
        <p className="mt-2 text-sm leading-6 text-muted-foreground">
          Quản lý trạng thái email và thông tin đăng nhập cho tài khoản SQB của bạn.
        </p>
      </div>
      <AccountSettingsScreen />
    </div>
  );
}
