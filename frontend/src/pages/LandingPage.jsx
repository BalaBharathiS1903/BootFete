import EventWordmark from '../components/common/EventWordmark';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Accordion, AccordionItem, Avatar, AvatarGroup, Button, Card, Chip,
  Navbar, NavbarBrand, NavbarContent, NavbarItem,
} from '@heroui/react';
import {
  ArrowDown, ArrowUpRight, CalendarDays, MapPin, Menu, Plus, Ticket,
  Trophy, Users, X,
} from 'lucide-react';
import { FEST_META as fest } from '../data/eventConfig';
import FestivalBackdrop from '../components/landing/FestivalBackdrop';
import FestivalEvents from '../components/landing/FestivalEvents';
import { useProgram } from '../components/landing/homeData';
import '../components/landing/home.css';

const links = { Events: '#events', Schedule: '#schedule', Contact: '#contact' };
const date = new Intl.DateTimeFormat('en-GB', {
  day: 'numeric', month: 'short', year: 'numeric', timeZone: 'Asia/Kolkata',
}).format(new Date(fest.isoStart));

function HomeNav() {
  const [open, setOpen] = useState(false);
  return <Navbar position="sticky" className="fest-nav" classNames={{ wrapper: 'fest-wrap' }}
    onKeyDown={e => { if (e.key === 'Escape') setOpen(false); }}>
    <NavbarBrand><a className="fest-brand" href="#home" onClick={() => setOpen(false)}>
      <img src="/assets/home/logo.webp" width="44" height="44" alt="Bishop Heber College MCA" />
      <EventWordmark />
    </a></NavbarBrand>
    <NavbarContent id="fest-links" className={'fest-links' + (open ? ' is-open' : '')}>
      {Object.entries(links).map(([label, href]) => <NavbarItem key={label}>
        <a href={href} onClick={() => setOpen(false)}>{label}</a>
      </NavbarItem>)}
    </NavbarContent>
    <Button as={Link} to="/register" className="fest-btn" disableRipple>Register <ArrowUpRight size={18} /></Button>
    <Button className="fest-menu" aria-label={open ? 'Close menu' : 'Open menu'} aria-expanded={open}
      aria-controls="fest-links" onPress={() => setOpen(!open)} disableRipple>
      {open ? <X /> : <Menu />}
    </Button>
  </Navbar>;
}

function Countdown() {
  const start = Date.parse(fest.isoStart);
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, []);
  const left = Math.max(0, Math.floor((start - now) / 1000));
  if (now >= start) return <p className="fest-count">{date} · {fest.time}</p>;
  const units = { Days: left / 86400, Hours: left / 3600 % 24, Minutes: left / 60 % 60, Seconds: left % 60 };
  return <div className="fest-count" role="timer" aria-label={`Time until ${fest.name}`}>
    {Object.entries(units).map(([label, value]) =>
      <div key={label}><strong>{String(Math.floor(value)).padStart(2, '0')}</strong>{label}</div>)}
  </div>;
}

function Hero() {
  return <section className="fest-hero" aria-labelledby="fest-title">
    <FestivalBackdrop />
    <div className="fest-wrap">
      <div className="fest-intro">
        <Chip className="fest-label">MCA TECH FEST <span>/</span> 2027</Chip>
        <h1 id="fest-title" aria-label={fest.name}><EventWordmark /></h1>
        <p>Code. Create. Compete.</p>
        <p><strong>AGENTIX</strong> · Artificial Generative Emerging Neural Technology Intelligence Exploration</p>
        <div className="fest-meta">
          <time dateTime={fest.isoStart}><CalendarDays />{date}</time>
          <a href={fest.mapLink} title={fest.venue} target="_blank" rel="noreferrer"><MapPin />{fest.college}</a>
        </div>
        <div className="fest-actions">
          <Button as={Link} to="/register" className="fest-btn fest-sun" disableRipple>Register Now <ArrowUpRight /></Button>
          <Button as="a" href="#events" className="fest-btn fest-glass" disableRipple>View Events <ArrowDown size={19} /></Button>
        </div>
        <Countdown />
      </div>
      <picture className="fest-art">
        <source media="(max-width: 740px)" type="image/avif" srcSet="/assets/home/students-small.avif" />
        <source media="(max-width: 740px)" srcSet="/assets/home/students-small.webp" />
        <img width="1200" height="1000" alt="Three illustrated students celebrating around a laptop"
          src="/assets/home/students.webp" />
      </picture>
    </div>
  </section>;
}

function Community({ count }) {
  return <section className="fest-people fest-wrap" aria-label="Festival community">
    <div className="fest-joined">
      <AvatarGroup className="fest-avatars">
        {[1,2,3].map(n => <Avatar key={n} alt="" src={`/assets/home/avatar${n}.webp`} />)}
      </AvatarGroup>
      <strong>200+ students joined</strong>
    </div>
    <div><Trophy />{count} events</div><div><Users />Individual &amp; team events</div><div><Ticket />₹150 per participant</div>
  </section>;
}

const steps = [
  ['Register', 'Register through your department. Choose up to two events per student.'],
  ['Event lead approves', 'Watch your inbox for confirmation from the event lead.'],
  ['Attend with OTP login', 'Sign in with the code sent to your email and check your venue.'],
];
/** @type {[string, React.ReactNode][]} */
const faq = [
  ['Can I choose both individual and team events?', 'Yes. You can join one team event and one individual event if none of their rounds overlap.'],
  ['How much does it cost?', 'Registration costs ₹150 per participant, once for all selected events. There is no online payment step.'],
  ['How do I check my registration?', <span key="status">Use your registered email and roll number to <Link to="/status">check your status</Link>.</span>],
  ['Where do I find my venue?', <span key="venue">See the <Link to="/schedule">full schedule</Link> for room details. The festival takes place at {fest.venue}.</span>],
];

export default function LandingPage() {
  const { listings, timeline } = useProgram();
  return <div id="home" className="fest">
    <HomeNav />
    <main>
      <Hero />
      <Community count={listings.length} />
      <FestivalEvents events={listings} />
      <section id="schedule" className="fest-section fest-wrap">
        <h2>Day schedule</h2>
        <ol className="fest-timeline">
          {timeline.map(({ time, stage, names }) => <li key={time+stage}>
            <strong>{time}</strong><b>{stage}</b><span>{names.join(' · ')}</span>
          </li>)}
        </ol>
      </section>
      <section className="fest-steps fest-section"><div className="fest-wrap">
        <h2>How it works</h2>
        <ol>{steps.map(([title, copy], i) => <li key={title}>
          <b>0{i+1}</b><div><h3>{title}</h3><p>{copy}</p></div>
        </li>)}</ol>
      </div></section>
      <section className="fest-section fest-light"><div className="fest-wrap">
        <h2>Event heads</h2>
        <div className="fest-heads">{listings.map(e => <Card key={e.id} className="fest-card">
          <strong>{e.head}</strong><span>{e.title}</span>
        </Card>)}</div>
      </div></section>
      <section className="fest-section fest-wrap fest-help">
        <div><h2>Frequently asked</h2>
          <Accordion disableAnimation showDivider={false} className="fest-faq"
            itemClasses={{ trigger: 'fest-question', content: 'fest-answer', indicator: 'fest-plus' }}>
            {faq.map(([title, answer]) => <AccordionItem key={title} title={title} indicator={<Plus size={20} />}>
              {answer}
            </AccordionItem>)}
          </Accordion>
        </div>
        <aside className="fest-light"><h3>Quick rules</h3><p>Each student can choose up to two events with no overlapping rounds. <Link className="underline" to="/register">Register a department of up to 10 participants</Link>.
          Each student can join only one team per event. Check team sizes and event rules before registering.</p></aside>
      </section>
    </main>
    <footer id="contact" className="fest-footer">
      <div className="fest-footer-inner">
        <div>
          <div className="fest-footer-heading">
            <img className="fest-crest" src="/assets/crest.jpg" alt="Bishop Heber College crest"
              width="48" height="48" loading="lazy" />
            <div><strong>Bishop Heber College</strong><small>AUTONOMOUS</small></div>
          </div>
          <address>
            <p>Post Box No. 615, Tiruchirappalli – 620&nbsp;017, Tamil Nadu, India.</p>
            <a href={'tel:' + fest.phone.replace(/\D/g, '')}>{fest.phone}</a>
            <p>Tiruchirappalli, Tamil Nadu</p>
          </address>
        </div>
        <div>
          <div className="fest-footer-heading">
            <img src="/assets/mca.jpg" alt="" width="48" height="48" loading="lazy" />
            <EventWordmark className="text-2xl" />
          </div>
          <p>{fest.tagline}</p>
          <p>{fest.dateLabel}</p>
          <nav className="fest-footer-links" aria-label={`${fest.name} quick links`}>
            <Link to="/events">Events</Link>
            <Link to="/schedule">Schedule</Link>
            <Link to="/register">Register</Link>
            <Link to="/status">Check status</Link>
            <Link to="/login">Portal login</Link>
          </nav>
        </div>
      </div>
    </footer>
  </div>;
}
