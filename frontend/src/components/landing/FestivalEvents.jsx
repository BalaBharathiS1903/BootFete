import { roundLabel } from '../../data/eventConfig';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Button, Card, Chip, Modal, ModalBody, ModalContent, ModalFooter, ModalHeader, Tab, Tabs,
} from '@heroui/react';
import {
  ArrowUpRight, BrainCircuit, Bug, Clock, CodeXml, MapPin, Megaphone, Mic, PanelsTopLeft, Puzzle, Sparkles,
} from 'lucide-react';

const icons = {
  Debugging: Bug, 'Web Design': PanelsTopLeft, Quiz: BrainCircuit, 'AI Event': Sparkles,
  'Software Contest': CodeXml, 'Personality Contest': Mic, Marketing: Megaphone, Connection: Puzzle,
};
const tabs = ['Technical', 'Non-Technical'];

function RegisterLink({ event }) {
  return event.isOpen === false || event.completedAt ? <strong>Closed</strong> :
    <Button as={Link} to={event.register} className="fest-btn" disableRipple>Register <ArrowUpRight size={18} /></Button>;
}

export default function FestivalEvents({ events }) {
  const [selected, setSelected] = useState(null);
  return <section id="events" className="fest-section fest-light">
    <div className="fest-wrap">
      <h2>Explore events</h2>
      <Tabs aria-label="Event category" disableAnimation
        classNames={{ base: 'fest-switch', tabList: 'fest-tabs', tab: 'fest-tab', cursor: 'fest-cursor', panel: 'fest-panel' }}>
        {tabs.map(category => {
          const group = events.filter(e => e.category === category);
          return <Tab title={category} key={category}>
            <div className="fest-grid">
              {group.map(event => {
                const Icon = icons[event.title.split(' - ')[0]] || Sparkles;
                const first = event.slots.find(s => s.stage === 'PRELIMS') || event.slots[0];
                return <Card key={event.id} className="fest-card">
                  <div className="fest-row">
                    <span className="fest-icon"><Icon size={26} /></span>
                    <Chip className="fest-price">₹150 per participant · all events</Chip>
                  </div>
                  <h3>{event.title}</h3>
                  <p>{event.description}</p>
                  <div className="fest-slot">
                    <div><Clock />{first?.time || 'Time to be announced'}</div>
                    <div><MapPin />{first?.venue || 'Venue to be announced'}</div>
                  </div>
                  <div className="fest-row">
                    <Button className="fest-details" aria-label={'Details for ' + event.title}
                      onPress={() => setSelected(event)} disableRipple>Details</Button>
                    <RegisterLink event={event} />
                  </div>
                </Card>;
              })}
              {!group.length && <p>No events are currently listed in this category.</p>}
            </div>
          </Tab>;
        })}
      </Tabs>
    </div>
    <Modal isOpen={Boolean(selected)} onOpenChange={open => { if (!open) setSelected(null); }} disableAnimation
      classNames={{ wrapper: 'fest-modal-wrap', backdrop: 'fest-dim', base: 'fest-modal', closeButton: 'fest-close' }}>
      <ModalContent>
        {selected && <>
          <ModalHeader>{selected.title}</ModalHeader>
          <ModalBody>
            <p>{selected.description}</p>
            {selected.slots.map(slot => <p key={slot.stage}>
              <strong>{roundLabel(slot.stage)}</strong><br />{slot.time} · {slot.venue}
            </p>)}
          </ModalBody>
          <ModalFooter>
            {selected.details && <Link to={selected.details}>Full event rules</Link>}
            <RegisterLink event={selected} />
          </ModalFooter>
        </>}
      </ModalContent>
    </Modal>
  </section>;
}
