import EventWordmark from './EventWordmark';
import { Link } from 'react-router-dom';
import { Phone, MapPin } from 'lucide-react';
import { BootfeetLogo } from './MotionPrimitives';
import { FEST_META } from '../../data/eventConfig';

export default function Footer() {
  return (
    <footer className="mt-12 bg-[#0a1627] text-[#cbd5e1]">
      <div className="mx-auto max-w-7xl grid gap-9 px-8 py-8 sm:grid-cols-2 lg:grid-cols-[1.3fr_1fr_1fr] lg:py-12">
        <div className="space-y-5">
          <div className="flex gap-3 items-center">
            <img src="/assets/crest.jpg" alt="" className="w-[51px] h-[51px] p-1 bg-white rounded-xl object-contain" />
            <div><strong className="text-white text-lg tracking-tight">Bishop Heber College</strong>
              <p className="text-[#edb318] tracking-widest text-sm">AUTONOMOUS</p>
            </div>
          </div>
          <address className="not-italic max-w-[290px] leading-7">Post Box No. 615, Tiruchirappalli – 620 017, Tamil Nadu, India.</address>
          <div className="text-[#9bacbf] space-y-2">
            <a href="tel:04312770136" className="flex items-center gap-2 hover:text-white"><Phone size={15} color="#edb318" />0431-2770136</a>
            <p className="flex items-center gap-2"><MapPin size={15} color="#edb318"/>Tiruchirappalli, Tamil Nadu</p>
          </div>
        </div>
        <div className="space-y-3">
          <div className="flex items-center gap-3 text-white font-bold"><BootfeetLogo className="w-12 h-12 rounded-full"/> <EventWordmark className="text-2xl" /></div>
          <p>{FEST_META.tagline}</p><p>{FEST_META.dateLabel}</p>
        </div>
        <nav aria-label="Footer" className="grid grid-cols-2 gap-4 text-sm content-start">
          {Object.entries({'/':'Home','/events':'Events','/schedule':'Schedule','/register':'Register','/status':'Check Status','/login':'Portal Login'}).map(([to,label]) =>
            <Link className="hover:text-[#edb318]" key={to} to={to}>{label}</Link>)}
        </nav>
      </div>
    </footer>
  );
}
