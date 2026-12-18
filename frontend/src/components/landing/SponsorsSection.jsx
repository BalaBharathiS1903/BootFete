import { FadeUp } from '../common/MotionPrimitives';
import { SPONSORS } from '../../data/eventConfig';
import { BoardCard } from '../ui';

export default function SponsorsSection() {
  return (
    <section id="sponsors" className="py-12 px-4 sm:px-8 lg:px-12">
      <div className="w-full rounded-[28px] bg-white/85 border border-white shadow-soft p-6 sm:p-10">
        <FadeUp className="text-center max-w-xl mx-auto mb-8">
          <h2 className="font-display font-extrabold text-2xl text-[#1E2432]">
            Organised by the MCA Department.
          </h2>
          <p className="mt-1.5 text-xs sm:text-sm text-[#525E72]">
            Organised by student event heads from the Department of Master of Computer Application.
          </p>
        </FadeUp>

        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3.5">
          {SPONSORS.map((sp) => (
            <BoardCard key={sp.role} accent="info" interactive>
              <div className="text-left">
                <div className="text-[10px] font-bold uppercase tracking-wider text-[#525E72]">{sp.role}</div>
                <div className="font-display font-bold text-xs text-[#1E2432] mt-1">{sp.label}</div>
              </div>
            </BoardCard>
          ))}
        </div>
      </div>
    </section>
  );
}
