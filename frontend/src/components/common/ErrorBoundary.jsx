import React from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, RotateCcw } from 'lucide-react';
import { Button } from '../ui';

export default class ErrorBoundary extends React.Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false, message: '' };
  }

  static getDerivedStateFromError(error) {
    return { hasError: true, message: error?.message || 'An unexpected interface error occurred.' };
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="min-h-screen w-full ice-canvas flex items-center justify-center px-4 sm:px-8 lg:px-12 py-10">
          <div className="w-full bg-white rounded-[28px] border border-[#E2E8F0] shadow-frame p-10 sm:p-14 text-center">
            <div className="w-12 h-12 rounded-full bg-[#FEECEE] text-[#991B1B] flex items-center justify-center mx-auto mb-4">
              <AlertTriangle className="w-6 h-6" />
            </div>
            <h1 className="font-display font-extrabold text-xl text-[#1E2432]">Something went wrong</h1>
            <p className="text-xs text-[#525E72] mt-2">{this.state.message}</p>
            <div className="mt-6 flex items-center justify-center gap-3">
              <Button variant="primary" onClick={() => window.location.reload()}>
                <RotateCcw className="w-3.5 h-3.5" /> Reload
              </Button>
              <Link to="/" onClick={() => this.setState({ hasError: false, message: '' })}>
                <Button variant="secondary">Go Home</Button>
              </Link>
            </div>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
