import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Search, ArrowLeft, CreditCard, CheckCircle2, Clock, AlertCircle } from 'lucide-react';
import { api } from '../api/client';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import { EVENT_META } from '../data/eventConfig';

export default function StatusPage() {
  const [searchParams] = useSearchParams();
  const initialEmail = searchParams.get('email') || '';

  const [email, setEmail] = useState(initialEmail);
  const [registrations, setRegistrations] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const fetchHistory = async (targetEmail) => {
    if (!targetEmail) return;
    setError('');
    setLoading(true);
    try {
      const { data } = await api.post('/public/registrations/history', { email: targetEmail });
      setRegistrations(data);
    } catch (err) {
      setError(err.response?.data?.error || 'Unable to fetch registration history.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (initialEmail) {
      fetchHistory(initialEmail);
    }
  }, [initialEmail]);

  const handleSubmit = (e) => {
    e.preventDefault();
    fetchHistory(email);
  };

  return (
    <div className="min-h-screen flex flex-col ice-bg text-[#1E293B]">
      <Navbar />
      <main className="flex-1 max-w-3xl w-full mx-auto px-4 sm:px-6 py-12">
        <Link to="/" className="inline-flex items-center gap-2 text-sm font-medium text-[#64748B] hover:text-[#1E293B] mb-6">
          <ArrowLeft className="w-4 h-4" />
          Back to {EVENT_META.name}
        </Link>

        <div className="glass-card rounded-3xl p-6 sm:p-10 shadow-soft">
          <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">My Registrations &amp; Payment</h1>
          <p className="text-sm text-[#64748B] mt-1">
            Enter your registered email ID to view your event history and complete any pending payments.
          </p>

          <form onSubmit={handleSubmit} className="mt-6 flex flex-col sm:flex-row gap-3">
            <div className="relative flex-1">
              <Search className="w-4 h-4 text-[#64748B] absolute left-4 top-3.5" />
              <input
                type="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="Enter your registered email ID"
                className="w-full pl-11 pr-4 py-3 rounded-full bg-white/90 border border-white text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B] text-sm shadow-sm"
              />
            </div>
            <button
              type="submit"
              disabled={loading}
              className="bg-[#1E293B] text-white font-semibold px-7 py-3 rounded-full hover:bg-slate-800 disabled:opacity-50 text-sm"
            >
              {loading ? 'Searching...' : 'View History'}
            </button>
          </form>

          {error && (
            <div className="mt-5 flex items-center gap-2 bg-red-50 border border-red-200 text-red-800 p-4 rounded-2xl text-sm">
              <AlertCircle className="w-5 h-5 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {registrations && (
            <div className="mt-8 space-y-4">
              {registrations.length === 0 ? (
                <div className="text-center py-8 bg-[#FAF9F6] rounded-2xl border border-black/5 text-sm text-neutral-600">
                  No registrations found for <strong>{email}</strong>.{' '}
                  <Link to="/register" className="text-black font-semibold underline">
                    Register now
                  </Link>
                </div>
              ) : (
                registrations.map((reg) => {
                  const isPaidOrFree = reg.paymentStatus === 'PAID' || reg.paymentStatus === 'FREE';
                  return (
                    <div
                      key={reg.registrationCode}
                      className="bg-white rounded-2xl p-5 border border-[#1B5E43]/10 flex flex-col gap-4 shadow-sm"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <div>
                          <div className="text-xs font-bold uppercase text-[#5B6860]">Registration ID</div>
                          <div className="font-display font-extrabold text-lg text-[#1C2A22]">
                            {reg.registrationCode}
                          </div>
                        </div>

                        <span
                          className={`inline-flex items-center gap-1.5 text-xs font-bold px-3 py-1 rounded-full ${
                            isPaidOrFree
                              ? 'bg-[#DCE8D8] text-[#1B5E43]'
                              : reg.paymentStatus === 'PENDING'
                              ? 'bg-[#F5EBD6] text-[#8A611C]'
                              : 'bg-[#F4D3D0] text-[#9B2C2C]'
                          }`}
                        >
                          {isPaidOrFree ? <CheckCircle2 className="w-3.5 h-3.5" /> : <Clock className="w-3.5 h-3.5" />}
                          {reg.paymentStatus}
                        </span>
                      </div>

                      <div className="space-y-2">
                        {reg.events.map((ev) => (
                          <div
                            key={ev.id}
                            className="bg-[#FAF8F4] px-4 py-2.5 rounded-xl border border-[#1B5E43]/10 flex items-center justify-between text-sm"
                          >
                            <div>
                              <div className="font-bold text-[#1C2A22]">{ev.title}</div>
                              <div className="text-xs text-[#5B6860]">{ev.eventDate} · {ev.eventTime}</div>
                            </div>
                            <span className="font-bold text-[#1B5E43]">
                              {Number(ev.fee) === 0 ? 'FREE' : `₹${ev.fee}`}
                            </span>
                          </div>
                        ))}
                      </div>

                      <div className="pt-3 border-t border-[#1B5E43]/10 flex flex-wrap items-center justify-between gap-2">
                        <div className="text-sm font-bold text-[#1C2A22]">
                          Total: {Number(reg.totalAmount) === 0 ? 'FREE' : `₹${reg.totalAmount}`}
                          {reg.utrNumber && (
                            <span className="ml-3 text-xs font-medium text-[#5B6860]">
                              UTR: {reg.utrNumber}
                            </span>
                          )}
                        </div>

                        {!isPaidOrFree && (
                          <Link
                            to={`/pay/${reg.registrationCode}`}
                            className="inline-flex items-center gap-2 bg-[#1B5E43] text-white text-sm font-semibold px-5 py-2.5 rounded-full hover:bg-[#154b35] transition-colors"
                          >
                            <CreditCard className="w-4 h-4" />
                            {reg.paymentStatus === 'REJECTED' ? 'Resubmit UTR / Pay' : 'Proceed to Pay'}
                          </Link>
                        )}
                      </div>
                      {reg.paymentStatus === 'REJECTED' && reg.rejectionReason && (
                        <div className="text-xs text-red-700 bg-red-50 px-3 py-2 rounded-xl">
                          Rejection reason: {reg.rejectionReason}
                        </div>
                      )}
                    </div>
                  );
                })
              )}
            </div>
          )}
        </div>
      </main>
      <Footer />
    </div>
  );
}
