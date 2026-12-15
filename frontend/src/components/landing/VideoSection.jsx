import { useRef, useState } from 'react';
import { Pause, Play } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { VIDEO_EXPERIENCE } from '../../data/eventConfig';

export default function VideoSection() {
  const videoRef = useRef(null);
  const [playing, setPlaying] = useState(false);

  const togglePlay = () => {
    const v = videoRef.current;
    if (!v) return;
    if (v.paused) {
      v.play();
      setPlaying(true);
    } else {
      v.pause();
      setPlaying(false);
    }
  };

  return (
    <section className="py-16 px-4 sm:px-6 bg-white border-b border-black/5">
      <div className="max-w-6xl mx-auto">
        <FadeUp>
          <div className="relative aspect-video rounded-[2rem] overflow-hidden border border-black/10 shadow-soft bg-[#111111]">
            <video
              ref={videoRef}
              src={VIDEO_EXPERIENCE.videoUrl}
              poster={VIDEO_EXPERIENCE.poster}
              preload="none"
              playsInline
              muted
              onEnded={() => setPlaying(false)}
              className="w-full h-full object-cover"
            />

            {/* Dark overlay when paused */}
            <div
              className={`absolute inset-0 transition-opacity duration-300 flex flex-col items-center justify-center text-center p-6 ${
                playing ? 'bg-black/10 opacity-0 hover:opacity-100' : 'bg-black/50 opacity-100'
              }`}
            >
              <button
                type="button"
                onClick={togglePlay}
                aria-label={playing ? 'Pause event video' : 'Play event video'}
                className="w-16 h-16 sm:w-20 sm:h-20 rounded-full bg-[#BCA7F5] text-[#111111] flex items-center justify-center shadow-lg hover:scale-105 transition-transform"
              >
                {playing ? <Pause className="w-7 h-7" /> : <Play className="w-7 h-7 ml-1" />}
              </button>

              {!playing && (
                <div className="mt-5 max-w-lg">
                  <h3 className="font-display font-extrabold text-2xl sm:text-3xl text-white">
                    {VIDEO_EXPERIENCE.title}
                  </h3>
                  <p className="mt-2 text-xs sm:text-sm text-neutral-200">
                    {VIDEO_EXPERIENCE.description}
                  </p>
                </div>
              )}
            </div>
          </div>
        </FadeUp>
      </div>
    </section>
  );
}
