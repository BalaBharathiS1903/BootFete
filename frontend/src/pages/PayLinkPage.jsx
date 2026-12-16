import { useEffect, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import { CheckCircle2, AlertCircle, QrCode, Clock, Upload } from 'lucide-react';
import { api, BACKEND_ORIGIN } from '../api/client';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';

const MAX_FILE_BYTES = 5 * 1024 * 1024;
const ALLOWED_MIME = ['image/png', 'image/jpeg', 'image/webp'];

export default function PayLinkPage() {
  const { registrationCode } = useParams();
  const [info, setInfo] = useState(null);
  const [utr, setUtr] = useState('');
  const [file, setFile] = useState(null);
  const [previewUrl, setPreviewUrl] = useState('');
  const [utrSubmitted, setUtrSubmitted] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const loadInfo = () => {
    api.get(`/public/registrations/pay/${registrationCode}`)
      .then((res) => {
        setInfo(res.data);
      })
      .catch((err) => setError(err.response?.data?.error || 'Registration not found.'));
  };

  useEffect(() => {
    loadInfo();
  }, [registrationCode]);

  useEffect(() => {
    return () => {
      if (previewUrl) {
        URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  const handleFileChange = (e) => {
    const selected = e.target.files?.[0];
    if (!selected) return;
    setError('');

    if (!ALLOWED_MIME.includes(selected.type)) {
      setError('Only PNG, JPG, or WEBP screenshot images are allowed.');
      e.target.value = '';
      return;
    }
    if (selected.size > MAX_FILE_BYTES) {
      setError('Screenshot size must not exceed 5MB.');
      e.target.value = '';
      return;
    }

    if (previewUrl) {
      URL.revokeObjectURL(previewUrl);
    }
    setFile(selected);
    setPreviewUrl(URL.createObjectURL(selected));
  };

  const handleManualUtr = async (e) => {
    e.preventDefault();
    if (loading) return;
    setError('');

    const cleanUtr = utr.trim();
    if (!/^[A-Za-z0-9\-]{6,40}$/.test(cleanUtr)) {
      setError('Please enter a valid UTR / transaction reference number (6-40 alphanumeric characters).');
      return;
    }

    if (!file && !info?.screenshotUploaded) {
      setError('Please upload your payment screenshot.');
      return;
    }

    setLoading(true);
    try {
      const formData = new FormData();
      formData.append('registrationCode', registrationCode);
      formData.append('utrNumber', cleanUtr);
      if (file) {
        formData.append('screenshot', file);
      }

      await api.post('/public/registrations/manual-upi', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });
      setUtrSubmitted(true);
      setFile(null);
      setUtr('');
      loadInfo();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to submit payment details.');
    } finally {
      setLoading(false);
    }
  };

  const upiUri = info?.upiId
    ? `upi://pay?pa=${encodeURIComponent(info.upiId)}&pn=${encodeURIComponent(info.upiName || 'BOOTFETE')}&am=${info.totalAmount}&cu=INR&tn=${encodeURIComponent(info.registrationCode)}`
    : '';
  const qrSrc = info?.qrImageUrl
    ? `${BACKEND_ORIGIN}${info.qrImageUrl}`
    : upiUri
    ? `https://api.qrserver.com/v1/create-qr-code/?size=220x220&data=${encodeURIComponent(upiUri)}`
    : '';

  const isPaid = info && (info.paymentStatus === 'PAID' || info.paymentStatus === 'FREE');

  return (
    <div className="min-h-screen flex flex-col ice-bg text-[#1E293B]">
      <Navbar />
      <main className="flex-1 max-w-2xl w-full mx-auto px-4 py-12">
        <div className="glass-card rounded-3xl p-6 sm:p-8 shadow-soft space-y-6">
          {error && (
            <div className="flex items-start gap-2.5 bg-red-50 border border-red-200 text-red-800 p-4 rounded-2xl text-sm">
              <AlertCircle className="w-5 h-5 shrink-0 mt-0.5" />
              <span>{error}</span>
            </div>
          )}

          {info && (
            <>
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <div className="text-xs font-bold uppercase text-[#64748B]">Registration ID</div>
                  <h1 className="font-display font-extrabold text-2xl text-[#1E293B]">{info.registrationCode}</h1>
                  <div className="text-sm text-[#64748B]">Register No: {info.registerNo}</div>
                </div>
                <span
                  className={`inline-flex items-center gap-1.5 text-xs font-bold px-3.5 py-1.5 rounded-full ${
                    isPaid
                      ? 'bg-emerald-100 text-emerald-800'
                      : info.paymentStatus === 'REJECTED'
                      ? 'bg-red-100 text-red-800'
                      : 'bg-amber-100 text-amber-800'
                  }`}
                >
                  {isPaid ? <CheckCircle2 className="w-4 h-4" /> : <Clock className="w-4 h-4" />}
                  {info.paymentStatus}
                </span>
              </div>

              {info.paymentStatus === 'REJECTED' && info.rejectionReason && (
                <div className="bg-red-50 border border-red-200 text-red-800 p-4 rounded-2xl text-sm">
                  <strong>Payment Rejected:</strong> {info.rejectionReason}. Please upload a clear screenshot and valid UTR below.
                </div>
              )}

              <div className="space-y-2">
                {info.events.map((ev) => (
                  <div key={ev.id} className="flex justify-between text-sm bg-white/80 p-3.5 rounded-xl border border-white">
                    <span className="font-semibold text-[#1E293B]">{ev.title}</span>
                    <span className="font-bold text-[#1E293B]">₹{ev.fee}</span>
                  </div>
                ))}
                <div className="flex justify-between items-center pt-2 text-lg font-extrabold text-[#1E293B]">
                  <span>Total Payable</span>
                  <span>₹{info.totalAmount}</span>
                </div>
              </div>

              {isPaid ? (
                <div className="bg-[#DCE8F7] border border-white text-[#1E293B] p-5 rounded-2xl text-sm text-center">
                  Payment confirmed! Check your email for your pass, venue details, and Google Maps link.
                </div>
              ) : (
                <form onSubmit={handleManualUtr} className="bg-white/60 p-5 rounded-2xl border border-white space-y-5">
                  <div className="flex items-center gap-2 font-display font-bold text-lg text-[#1E293B]">
                    <QrCode className="w-5 h-5 text-[#1E293B]" />
                    Scan QR &amp; Upload Payment Screenshot
                  </div>

                  <div className="flex flex-col sm:flex-row items-center gap-5">
                    {qrSrc && (
                      <img
                        src={qrSrc}
                        alt="UPI Payment QR Code"
                        className="w-44 h-44 object-contain rounded-2xl border border-white bg-white p-2 shadow-sm"
                      />
                    )}
                    <div className="text-sm text-[#64748B] space-y-2">
                      <div>1. Scan this QR code using GPay, PhonePe, or Paytm.</div>
                      {info.upiId && (
                        <div>
                          2. Or pay <strong className="text-[#1E293B]">₹{info.totalAmount}</strong> to UPI ID:{' '}
                          <strong className="text-[#1E293B] select-all">{info.upiId}</strong>
                        </div>
                      )}
                      <div>3. Enter the UTR number and upload your payment screenshot below.</div>
                    </div>
                  </div>

                  {(utrSubmitted || info.screenshotUploaded) && (
                    <div className="bg-[#DCE8F7] border border-white text-[#1E293B] p-3.5 rounded-xl text-xs font-semibold">
                      Payment proof is on file{info.utrNumber ? ` (UTR: ${info.utrNumber})` : ''} and pending admin verification.
                    </div>
                  )}

                  <div className="space-y-4">
                    <div>
                      <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">
                        UTR / Transaction Reference Number
                      </label>
                      <input
                        required
                        minLength={6}
                        maxLength={40}
                        pattern="[A-Za-z0-9\-]{6,40}"
                        value={utr}
                        onChange={(e) => setUtr(e.target.value)}
                        placeholder="e.g. 412345678901"
                        className="w-full px-4 py-3 rounded-full border border-white bg-white/90 text-[#1E293B] placeholder-[#64748B]/70 text-sm focus:outline-none focus:border-[#1E293B]"
                      />
                    </div>

                    <div>
                      <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">
                        Payment Screenshot (PNG, JPG, WEBP · max 5MB)
                      </label>
                      <label className="flex items-center justify-center gap-2 w-full px-4 py-4 rounded-2xl border-2 border-dashed border-[#1E293B]/20 bg-white/80 hover:border-[#1E293B] cursor-pointer text-sm font-medium text-[#1E293B]">
                        <Upload className="w-4 h-4 text-[#1E293B]" />
                        <span>{file ? file.name : info.screenshotUploaded ? 'Upload replacement screenshot (optional)' : 'Choose payment screenshot image'}</span>
                        <input
                          type="file"
                          accept="image/png,image/jpeg,image/webp"
                          onChange={handleFileChange}
                          className="hidden"
                        />
                      </label>
                      {previewUrl && (
                        <img
                          src={previewUrl}
                          alt="Selected Payment Screenshot Preview"
                          className="mt-3 max-h-56 rounded-xl border border-white object-contain bg-white"
                        />
                      )}
                    </div>

                    <button
                      type="submit"
                      disabled={loading}
                      className="w-full bg-[#1E293B] text-white font-semibold py-3.5 rounded-full hover:bg-slate-800 disabled:opacity-50 text-sm"
                    >
                      {loading ? 'Uploading...' : 'Submit Payment Proof'}
                    </button>
                  </div>
                </form>
              )}
            </>
          )}

          <div className="flex justify-center gap-6 text-xs text-slate-500 pt-2">
            <Link to="/status" className="underline hover:text-black">My Registrations</Link>
            <Link to="/" className="underline hover:text-black">Return Home</Link>
          </div>
        </div>
      </main>
      <Footer />
    </div>
  );
}
