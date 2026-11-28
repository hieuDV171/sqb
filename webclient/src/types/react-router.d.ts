import type { NavigateOptions, To } from 'react-router';

declare module 'react-router' {
  // App.tsx uses the declarative BrowserRouter.
  interface NavigateFunction {
    (to: To, options?: NavigateOptions): void;
    (delta: number): void;
  }
}
