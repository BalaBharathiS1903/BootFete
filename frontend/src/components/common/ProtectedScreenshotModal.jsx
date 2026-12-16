import { useEffect, useState } from 'react';
import { X } from 'lucide-react';
import { fetchProtectedImageObjectUrl } from '../../api/client';

export default function ProtectedScreenshotModal({ screenshotPath, onClose }) {
  const [imageUrl, setImageUrl] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    if (!screenshotPath) return undefined;
    let active = true;
    let createdUrl = '';
    setImageUrl('');
    setError('');

    fetchProtectedImageObjectUrl(screenshotPath)
      .then((url) => {
        if (!active) {
          URL.revokeObjectURL(url);
          return;
        }
        createdUrl = url;
        setImageUrl(url);
      })
      .catch(() => {
        if (active) setError('Unable to load payment screenshot.');
      });

    return () => {
      active = false;
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl);
      }
    };
  }, [screenshotPath]);

  if (!screenshotPath) return null;

  return (
    <div
      onClick={onClose}
      className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4"
    >
      <div onClick={(e) => e.stopPropagation()} className="bg-white rounded-3xl p-4 max-w-lg w-full space-y-3">
        <div className="flex items-center justify-between px-2">
          <h2 className="font-display font-bold text-base">Student Payment Screenshot</h2>
          <button type="button" onClick={onClose} aria-label="Close screenshot modal">
            <X className="w-5 h-5" />
          </button>
        </div>
        {error ? (
          <div className="p-6 text-center text-sm text-red-600">{error}</div>
        ) : !imageUrl ? (
          <div className="p-8 text-center text-sm text-[#64748B]">Loading screenshot...</div>
        ) : (
          <img
            src={imageUrl}
            alt="Student Payment Screenshot"
            className="w-full max-h-[70vh] object-contain rounded-2xl bg-neutral-50"
          />
        )}
      </div>
    </div>
  );
}
