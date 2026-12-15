import { Link } from 'react-router-dom';
import { BootfeetLogo } from './MotionPrimitives';
import { EVENT_META } from '../../data/eventConfig';

export default function Footer() {
  return (
    <footer className="bg-white/60 backdrop-blur-md border-t border-white/80 pt-14 pb-10">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 grid sm:grid-cols-2 lg:grid-cols-5 gap-10 text-sm text-[#64748B]">
        <div className="lg:col-span-2">
          <div className="flex items-center gap-2.5 font-display font-extrabold text-lg text-[#1E293B] mb-3">
            <BootfeetLogo className="w-8 h-8" />
            <span>{EVENT_META.name}</span>
          </div>
          <p className="leading-relaxed max-w-sm">
            {EVENT_META.tagline} conducted by the Department of {EVENT_META.department},{' '}
            {EVENT_META.college}.
          </p>
        </div>

        <div>
          <div className="font-bold text-[#1E293B] mb-3 text-xs uppercase tracking-wider">Explore</div>
          <ul className="space-y-2">
            <li><a href="/#home" className="hover:text-[#1E293B]">Home</a></li>
            <li><a href="/#about" className="hover:text-[#1E293B]">About</a></li>
            <li><a href="/#events" className="hover:text-[#1E293B]">Events</a></li>
            <li><a href="/#highlights" className="hover:text-[#1E293B]">Highlights</a></li>
          </ul>
        </div>

        <div>
          <div className="font-bold text-[#1E293B] mb-3 text-xs uppercase tracking-wider">Information</div>
          <ul className="space-y-2">
            <li><a href="/#about" className="hover:text-[#1E293B]">Event Schedule</a></li>
            <li><Link to="/register" className="hover:text-[#1E293B]">Registration</Link></li>
            <li><a href={EVENT_META.googleFormUrl} target="_blank" rel="noreferrer" className="hover:text-[#1E293B]">Google Form</a></li>
            <li><Link to="/status" className="hover:text-[#1E293B]">My Registrations</Link></li>
          </ul>
        </div>

        <div>
          <div className="font-bold text-[#1E293B] mb-3 text-xs uppercase tracking-wider">Contact</div>
          <ul className="space-y-2">
            <li>{EVENT_META.email}</li>
            <li>{EVENT_META.phone}</li>
            <li>{EVENT_META.venue}</li>
          </ul>
        </div>
      </div>

      <div className="max-w-6xl mx-auto px-4 sm:px-6 mt-12 pt-6 border-t border-[#1E293B]/10 flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-[#64748B]">
        <span>Copyright © 2026 {EVENT_META.name}. All rights reserved.</span>
        <span>{EVENT_META.date} · {EVENT_META.venue}</span>
      </div>
    </footer>
  );
}
