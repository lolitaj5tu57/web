import { label } from '../constants/options'
import type { Bio } from '../types/api'

interface BioDetailsProps {
  bio: Bio
  /** My own bio: items we have in common are highlighted. */
  mine?: Bio
  /** Cards show only the habit rows; the profile page shows everything. */
  compact?: boolean
}

/** Someone else's bio, read only. */
export function BioDetails({ bio, mine, compact = false }: BioDetailsProps) {
  return (
    <dl className="bio-details">
      {/* Highlighted when I struggle with it too (peer) or already beat it (I could mentor them). */}
      <BioRow term="Struggles with" values={bio.struggles} common={mine && [...mine.struggles, ...mine.beaten]} />
      {/* Beaten is optional, so the row is hidden when empty. Highlighted when it is one of MY struggles (mentor). */}
      {bio.beaten.length ? <BioRow term="Has beaten" values={bio.beaten} common={mine?.struggles} /> : null}
      <BioRow term="Instead, into" values={bio.instead} common={mine?.instead} />
      {compact ? null : (
        <>
          <BioRow term="Chronotype" values={bio.chronotype ? [bio.chronotype] : []} />
          <BioRow term="Check-ins" values={bio.checkInStyles} common={mine?.checkInStyles} />
          <BioRow term="Tone" values={bio.tone ? [bio.tone] : []} />
        </>
      )}
    </dl>
  )
}

function BioRow({ term, values, common = [] }: { term: string; values: string[]; common?: string[] }) {
  return (
    <div className="bio-row">
      <dt>{term}</dt>
      <dd className="tags">
        {values.map((value) =>
          common.includes(value) ? (
            <span key={value} className="tag tag-match" title="You have this too">
              {label(value)}
            </span>
          ) : (
            <span key={value} className="tag">
              {label(value)}
            </span>
          ),
        )}
      </dd>
    </div>
  )
}
