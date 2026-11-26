import { Component, type ErrorInfo, type ReactNode } from 'react';
import { Button } from './reusable';

interface Props {
  children?: ReactNode;
}

interface State {
  hasError: boolean;
  error: Error | null;
}

/**
 * Global application error boundary component.
 * Intercepts uncaught runtime exceptions in child component trees, logs structural
 * traces, and displays a resilient fallback recovery UI rather than allowing blank screens.
 */
export default class ErrorBoundary extends Component<Props, State> {
  public state: State = {
    hasError: false,
    error: null,
  };

  public static getDerivedStateFromError(error: Error): State {
    // Update state so the next render will display the fallback UI
    return { hasError: true, error };
  }

  public componentDidCatch(error: Error, errorInfo: ErrorInfo): void {
    // Log exception context to client console for diagnostic inspection
    console.error('Uncaught component exception intercepted by ErrorBoundary:', error, errorInfo);
  }

  private handleReset = (): void => {
    this.setState({ hasError: false, error: null });
    window.location.reload();
  };

  public render(): ReactNode {
    if (this.state.hasError) {
      return (
        <div className="container d-flex flex-column align-items-center justify-content-center min-vh-100 py-5 text-center">
          <div className="card shadow-sm border-0 p-5 max-w-md w-100" style={{ maxWidth: '540px', borderRadius: '16px' }}>
            <div className="mb-4">
              <div className="d-inline-flex align-items-center justify-content-center bg-danger bg-opacity-10 text-danger rounded-circle" style={{ width: '72px', height: '72px' }}>
                <i className="bi bi-exclamation-octagon-fill fs-2"></i>
              </div>
            </div>
            <h2 className="h4 fw-bold text-dark mb-2">Unexpected Application Error</h2>
            <p className="text-secondary small mb-4">
              We encountered a temporary interface interruption while processing this view. Our recovery protocols have isolated the issue to safeguard your session data.
            </p>
            {this.state.error && (
              <div className="bg-light p-3 rounded mb-4 text-start font-monospace text-muted small overflow-auto" style={{ maxHeight: '120px', fontSize: '0.8rem' }}>
                {this.state.error.message || 'Unknown render runtime exception.'}
              </div>
            )}
            <div className="d-grid gap-2">
              <Button
                variant="primary"
                size="lg"
                onClick={this.handleReset}
                className="fw-semibold d-flex align-items-center justify-content-center gap-2 shadow-sm"
                icon="bi-arrow-clockwise"
              >
                <span>Reload Application</span>
              </Button>
              <Button
                variant="outline-secondary"
                onClick={() => window.location.href = '/'}
                className="d-flex align-items-center justify-content-center gap-2"
                icon="bi-house-door"
              >
                <span>Return to Homepage</span>
              </Button>
            </div>
          </div>
        </div>
      );
    }

    return this.props.children;
  }
}
