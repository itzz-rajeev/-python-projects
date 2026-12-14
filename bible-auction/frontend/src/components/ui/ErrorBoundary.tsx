import { Component, type ErrorInfo, type ReactNode } from 'react';

interface Props {
  children: ReactNode;
  /** When this value changes, a caught error is cleared and the children render again. */
  resetKey?: string;
  fallback: (reload: () => void) => ReactNode;
}

interface State {
  error: Error | null;
  key?: string;
}

/** Catches render errors so a single broken panel never blanks the whole game. */
class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null, key: this.props.resetKey };

  static getDerivedStateFromError(error: Error): Partial<State> {
    return { error };
  }

  static getDerivedStateFromProps(props: Props, state: State): Partial<State> | null {
    return props.resetKey !== state.key ? { error: null, key: props.resetKey } : null;
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('UI error caught by boundary', error, info.componentStack);
  }

  render() {
    if (this.state.error) return this.props.fallback(() => window.location.reload());
    return this.props.children;
  }
}

/** Around the phase panel: recovers automatically on the next phase change. */
export function StageErrorBoundary({ resetKey, children }: { resetKey: string; children: ReactNode }) {
  return (
    <ErrorBoundary
      resetKey={resetKey}
      fallback={(reload) => (
        <div className="card p-6 text-center" role="alert">
          <p className="font-bold text-muted">This screen hit a snag. It will refresh on the next update.</p>
          <button onClick={reload} className="mt-3 rounded-xl bg-white/10 px-4 py-2 font-bold hover:bg-white/20">Reload now</button>
        </div>
      )}
    >
      {children}
    </ErrorBoundary>
  );
}

/** Last resort around the whole app: never show a blank page. Your seat survives a reload. */
export function AppErrorBoundary({ children }: { children: ReactNode }) {
  return (
    <ErrorBoundary
      fallback={(reload) => (
        <div className="bg-stage grid min-h-screen place-items-center p-6 text-center" role="alert">
          <div className="card max-w-sm p-8">
            <h1 className="font-display text-2xl text-gold">Oops!</h1>
            <p className="mt-2 text-muted">Something went wrong on this screen. Reloading puts you straight back in your game.</p>
            <button onClick={reload} className="mt-6 rounded-2xl bg-gold px-6 py-3 font-extrabold text-[#3b2a07]">Reload</button>
          </div>
        </div>
      )}
    >
      {children}
    </ErrorBoundary>
  );
}
