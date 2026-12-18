import { Link } from 'react-router-dom';
import { ArrowRight, Sparkles } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { FEST_META } from '../../data/eventConfig';

export default function CtaSection() {
  return (
    <section className="py-14 px-4 sm:px-8 lg:px-12">
      <div className="w-full">
        <FadeUp>
          <div className="relative overflow-hidden rounded-[28px] bg-[#363D4E] text-white p-10 sm:p-14 text-center shadow-frame border border-[#475166]">
            <div
              aria-hidden="true"
              className="pointer-events-none absolute -top-24 -right-24 w-72 h-72 rounded-full bg-white/10 blur-3xl"
            />
            <div
              aria-hidden="true"
              className="pointer-events-none absolute -bottom-24 -left-24 w-72 h-72 rounded-full bg-[#DFE5EF]/15 blur-3xl"
            />

            <div className="inline-flex items-center gap-2 px-3.5 py-1 rounded-full bg-white/15 text-xs font-semibold text-white mb-5">
              <Sparkles className="w-3.5 h-3.5" />
              <span>{FEST_META.dateLabel} · Bishop Heber College</span>
            </div>

            <h2 className="font-display font-extrabold text-3xl sm:text-4xl tracking-tight leading-tight">
              Ready to Join BOOTFETE 2027?
              <br />
              Lock In Your Two Events Today.
            </h2>

            <p className="mt-3 text-xs sm:text-sm text-white/80 max-w-xl mx-auto">
              Register solo or create a squad link. Instant time-clash checks ensure you never miss Prelims or Finals.
            </p>

            <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
              <Link
                to="/register"
                className="inline-flex items-center gap-2 px-7 py-3 rounded-full bg-white text-[#1E2432] text-sm font-bold hover:bg-[#F4F7FC] transition shadow-soft"
              >
                Register Now <ArrowRight className="w-4 h-4" />
              </Link>
              <Link
                to="/schedule"
                className="inline-flex items-center gap-2 px-6 py-3 rounded-full bg-white/15 border border-white/25 text-white text-sm font-semibold hover:bg-white/25 transition"
              >
                View Schedule
              </Link>
            </div>
          </div>
        </FadeUp>
      </div>
    </section>
  );
}
