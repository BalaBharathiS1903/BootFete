import { useEffect, useMemo, useState } from 'react';
import { useSearchParams, useNavigate, Link } from 'react-router-dom';
import { CheckCircle2, AlertCircle, ArrowLeft } from 'lucide-react';
import { api } from '../api/client';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import { EVENT_META } from '../data/eventConfig';

export default function RegisterPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const preselectedId = Number(searchParams.get('event'));

  const [events, setEvents] = useState([]);
  const [selectedIds, setSelectedIds] = useState(preselectedId ? [preselectedId] : []);
  const [form, setForm] = useState({
    name: '',
    registerNo: '',
    college: '',
    department: '',
    year: '',
    email: '',
    phone: ''
  });
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [confirmed, setConfirmed] = useState(null);

  useEffect(() => {
    api.get('/public/events')
      .then((res) => setEvents(res.data))
      .catch(() => setError('Unable to load events. Please ensure the backend server is running.'));
  }, []);

  const totalAmount = useMemo(() => {
    return events
      .filter((e) => selectedIds.includes(e.id))
      .reduce((sum, e) => sum + Number(e.fee), 0);
  }, [events, selectedIds]);

  const toggleEvent = (id) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const launchRazorpay = async (registrationCode, studentInfo) => {
    const { data: order } = await api.post(`/payments/create-order/${registrationCode}`);

    const options = {
      key: order.keyId,
      amount: order.amountPaise,
      currency: order.currency,
      name: EVENT_META.name,
      description: `Registration ${registrationCode}`,
      order_id: order.orderId,
      prefill: {
        name: studentInfo.name,
        email: studentInfo.email,
        contact: studentInfo.phone
      },
      theme: { color: '#111111' },
      handler: async (response) => {
        try {
          await api.post('/payments/verify', {
            razorpayOrderId: response.razorpay_order_id,
            razorpayPaymentId: response.razorpay_payment_id,
            razorpaySignature: response.razorpay_signature
          });
          setConfirmed({
            registrationCode,
            paymentStatus: 'PAID',
            totalAmount: order.totalAmount
          });
        } catch (err) {
          setError(err.response?.data?.error || 'Payment verification failed.');
        } finally {
          setLoading(false);
        }
      },
      modal: {
        ondismiss: () => setLoading(false)
      }
    };

    if (!window.Razorpay) {
      setError('Razorpay SDK failed to load. Refresh and try again.');
      setLoading(false);
      return;
    }

    const rzp = new window.Razorpay(options);
    rzp.open();
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (selectedIds.length === 0) {
      setError('Please select at least one event.');
      return;
    }

    setLoading(true);
    try {
      const { data } = await api.post('/public/registrations', {
        ...form,
        eventIds: selectedIds
      });

      if (data.paymentStatus === 'FREE') {
        setConfirmed(data);
        setLoading(false);
      } else {
        navigate(`/pay/${data.registrationCode}`);
      }
    } catch (err) {
      setError(err.response?.data?.error || 'Registration failed. Please check your details.');
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen flex flex-col ice-bg text-[#1E293B]">
      <Navbar />
      <main className="flex-1 max-w-3xl w-full mx-auto px-4 sm:px-6 py-12">
        <Link to="/" className="inline-flex items-center gap-2 text-sm font-medium text-[#64748B] hover:text-[#1E293B] mb-6">
          <ArrowLeft className="w-4 h-4" />
          Back to {EVENT_META.name}
        </Link>

        {confirmed ? (
          <div className="glass-card rounded-3xl p-8 sm:p-10 shadow-soft text-center">
            <CheckCircle2 className="w-14 h-14 text-[#1E293B] mx-auto mb-4" />
            <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">Registration Confirmed!</h1>
            <p className="mt-2 text-[#64748B]">
              Your confirmation email with venue &amp; schedule details is on its way.
            </p>
            <div className="mt-6 inline-block bg-[#1E293B] text-white px-6 py-3 rounded-full font-bold">
              ID: {confirmed.registrationCode}
            </div>
            <div className="mt-4 text-sm text-[#64748B]">
              Status: <strong className="text-[#1E293B]">{confirmed.paymentStatus}</strong> · Amount: <strong className="text-[#1E293B]">₹{confirmed.totalAmount}</strong>
            </div>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="glass-card rounded-3xl p-6 sm:p-10 shadow-soft space-y-6">
            <div>
              <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">Register for {EVENT_META.name}</h1>
              <p className="text-sm text-[#64748B] mt-1">
                {EVENT_META.date} · {EVENT_META.venue}
              </p>
              <a
                href={EVENT_META.googleFormUrl}
                target="_blank"
                rel="noreferrer"
                className="inline-block mt-2 text-xs font-semibold text-[#1E293B] underline hover:opacity-80"
              >
                Or register via Google Form →
              </a>
            </div>

            {error && (
              <div className="bg-red-50 border border-red-200 text-red-800 p-4 rounded-2xl text-sm space-y-2">
                <div className="flex items-start gap-2.5">
                  <AlertCircle className="w-5 h-5 shrink-0 mt-0.5" />
                  <span>{error}</span>
                </div>
                {error.toLowerCase().includes('already registered') && (
                  <div className="pl-7">
                    <Link
                      to={`/status?email=${encodeURIComponent(form.email)}`}
                      className="inline-block font-bold text-black underline"
                    >
                      View your registration history &amp; proceed to payment →
                    </Link>
                  </div>
                )}
              </div>
            )}

            <div className="grid sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Full Name</label>
                <input
                  required
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  className="w-full px-4 py-3 rounded-full bg-white/85 border border-white text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B]"
                  placeholder="Arjun Kumar"
                />
              </div>
              <div>
                <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Register Number</label>
                <input
                  required
                  value={form.registerNo}
                  onChange={(e) => setForm({ ...form, registerNo: e.target.value })}
                  className="w-full px-4 py-3 rounded-full bg-white/85 border border-white text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B] uppercase"
                  placeholder="25MCA001"
                />
              </div>
              <div className="sm:col-span-2">
                <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">College</label>
                <input
                  required
                  value={form.college}
                  onChange={(e) => setForm({ ...form, college: e.target.value })}
                  className="w-full px-4 py-3 rounded-full bg-white/85 border border-white text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B]"
                  placeholder="Bishop Heber College, Trichy"
                />
              </div>
              <div>
                <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Department</label>
                <input
                  required
                  value={form.department}
                  onChange={(e) => setForm({ ...form, department: e.target.value })}
                  className="w-full px-4 py-3 rounded-full bg-white/85 border border-white text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B]"
                  placeholder="MCA"
                />
              </div>
              <div>
                <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Year</label>
                <input
                  type="text"
                  required
                  value={form.year}
                  onChange={(e) => setForm({ ...form, year: e.target.value })}
                  className="w-full px-4 py-3 rounded-full bg-white/85 border border-white text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B]"
                  placeholder="e.g. I MCA or II BSc CS"
                />
              </div>
              <div>
                <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Email</label>
                <input
                  type="email"
                  required
                  value={form.email}
                  onChange={(e) => setForm({ ...form, email: e.target.value })}
                  className="w-full px-4 py-3 rounded-full bg-white/85 border border-white text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B]"
                  placeholder="student@college.edu"
                />
              </div>
              <div>
                <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Phone Number</label>
                <input
                  required
                  pattern="[0-9+\-\s]{10,15}"
                  value={form.phone}
                  onChange={(e) => setForm({ ...form, phone: e.target.value })}
                  className="w-full px-4 py-3 rounded-full bg-white/85 border border-white text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B]"
                  placeholder="9876543210"
                />
              </div>
            </div>

            <div>
              <label className="block text-xs font-bold uppercase text-[#64748B] mb-2">Select Events</label>
              <div className="grid sm:grid-cols-2 gap-3">
                {events.map((ev) => {
                  const active = selectedIds.includes(ev.id);
                  return (
                    <button
                      type="button"
                      key={ev.id}
                      onClick={() => toggleEvent(ev.id)}
                      className={`text-left p-4 rounded-2xl border transition-all ${
                        active
                          ? 'bg-[#DCE8F7] border-[#1E293B] shadow-sm'
                          : 'bg-white/80 border-white hover:bg-white'
                      }`}
                    >
                      <div className="flex items-center justify-between">
                        <span className="font-bold text-[#1E293B]">{ev.title}</span>
                        <span className="text-xs font-bold bg-[#1E293B] text-white px-2.5 py-0.5 rounded-full">
                          {Number(ev.fee) === 0 ? 'FREE' : `₹${ev.fee}`}
                        </span>
                      </div>
                      <div className="text-xs text-[#64748B] mt-1">{ev.eventTime}</div>
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="pt-4 border-t border-[#1E293B]/10 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div>
                <div className="text-xs text-[#64748B] font-semibold uppercase">Total Payable</div>
                <div className="font-display font-extrabold text-2xl text-[#1E293B]">
                  {totalAmount === 0 ? 'FREE' : `₹${totalAmount}`}
                </div>
              </div>

              <button
                type="submit"
                disabled={loading}
                className="bg-[#1E293B] text-white font-semibold px-8 py-3.5 rounded-full hover:bg-slate-800 disabled:opacity-50 transition-colors"
              >
                {loading ? 'Processing...' : totalAmount === 0 ? 'Confirm Registration' : 'Proceed to Pay'}
              </button>
            </div>
          </form>
        )}
      </main>
      <Footer />
    </div>
  );
}
