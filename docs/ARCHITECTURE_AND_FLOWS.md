# BOOTFETE architecture and flows

## Request routing and shared state

```mermaid
flowchart LR
    Browser[Phone or desktop] --> Edge[TLS endpoint]
    Edge --> N[Nginx]
    N -->|Static routes| UI[React and Vite build]
    N -->|API with rate limits| LB[least_conn and 32 keepalive connections]
    LB --> A[Spring Boot 1]
    LB --> B[Spring Boot 2]
    LB --> C[Spring Boot 3]
    A & B & C --> Cache[(Redis with TTL)]
    A & B & C --> Pool[HikariCP per instance]
    Pool --> DB[(MySQL 8)]
    A & B & C --> Mail[SMTP]
```

Terminate TLS before the HTTP gateway. Nginx limits authentication and registration traffic by IP. Its access log omits paths, queries and referrers to protect team links. Each replica checks the signed JWT, expiry, active user and token version. No sticky sessions are needed. Keep the same key across replicas. Use Redis across replicas for public event and schedule reads. Reserve MySQL connection headroom beyond the combined pool limits.

The client tracks concurrent requests and route loading in a single overlay. A slow request gets a 30-second HTTP timeout. A 35-second fallback clears a stalled loading indicator and displays an error. Registration and retest queues use database pages. Registration exports fetch related team rosters separately in the same read transaction to avoid paginating a collection join.

## Registration

```mermaid
flowchart TD
    Web[Public form with category tabs and clash hints] --> Validate
    Desk[Event Head manual entry for assigned event] --> Validate
    Sheets[Google Forms webhook or Sheets and CSV import] --> Validate
    Validate[Validate team size and identity] --> Locks[Lock events, existing team and student rows]
    Locks --> Check{Duplicate, max two exceeded, or any round overlaps?}
    Check -->|Yes| Fail[Roll back and return reason]
    Fail --> Import[Record conflict for imported rows]
    Check -->|No| Create[Create registration and student_event links]
    Create --> Pending[PENDING reserves the slot]
    Pending --> Receipt[Receipt with private team URL for teams]
    Pending --> Student[Owner can edit or cancel before forwarding]
```

Every member counts. Active registrations reserve prelims and finals. Two intervals on the same day conflict when each starts before the other ends. Adjacent rounds are allowed. Rejection and cancellation release the slot. Marketing - ADSPARK also checks college and department. The team URL is a bearer link. Anyone who has it can read that workspace. Public history omits its token. Archiving a team revokes access.

## Review and confirmation

```mermaid
flowchart TD
    P[PENDING] -->|Assigned Event Head approves| C[CONFIRMED]
    P -->|Assigned Event Head rejects with a reason| R[REJECTED]
    P -->|Student cancels own entry| X[CANCELLED]
    Admin[Admin with audited override] --> C
    Admin --> R
    C --> ID[Allocate or reuse participant IDs]
    ID --> Commit[Commit registration and membership changes]
    Commit --> Notify[Email each participant their ID, price, rounds, times, venue and roster]
    P -.-> Chat[Assigned Event Head can message students]
```

Roles are ADMIN, EVENT_HEAD and STUDENT. The coordinator is a name on the event record. Only the configured ADMIN_EMAIL may sign in as administrator. Event Heads can act only on their assigned event. An unassigned event stays pending until a head is assigned or Admin intervenes. Students may change their own pending entry. Only Admin can rename a shared team or archive an entire team. Edits to portal messages do not change previously delivered email.

## Email sign-in

```mermaid
sequenceDiagram
    actor Person
    participant UI as Login
    participant API as Spring
    participant DB as MySQL
    participant Mail as Mail worker
    Person->>UI: User ID or registered email
    UI->>API: POST /api/auth/otp
    API->>DB: Resolve identity and lock account
    opt Eligible and outside 30 second cooldown
        API->>DB: Store hash, expiry and reset failure count
        API-->>Mail: Dispatch after commit
        Mail-->>Person: Single-use six-digit code
    end
    API-->>UI: Generic acknowledgement
    Person->>UI: Enter code
    UI->>API: POST /api/auth/login or /api/admin/auth/login
    API->>DB: Lock account and check hash, expiry, attempts and access
    alt Valid
        API->>DB: Consume code
        API-->>UI: Expiring JWT and role
        UI->>API: Logout
        API->>DB: Increment token version
    else Invalid or expired
        API->>DB: Count failures for eligible account, invalidate at five
        API-->>UI: Generic failure
    end
```

Pending students can authenticate by registered email before confirmation using an internal provisional identity. Event Head approval or an admin confirmation gives them a permanent User ID. Ordinary codes last five minutes. An invitation from Event Head Access lasts five minutes. Resending replaces the previous code. Plain codes are confined to the verification request and delivery process.

## Live and practice assessments

```mermaid
flowchart TD
    Author[Admin prepares approved bank] --> Schedule[Create, schedule and open live or practice test]
    Schedule --> Enter[Request fullscreen and check eligibility]
    Enter --> Attempt[Start or resume server-timed attempt]
    Attempt --> Save[Autosave answers]
    Save -->|Submit or timeout| Grading[Grade and apply publication rules]
    Attempt --> Detect[Browser detects prohibited action or focus change]
    Detect --> Log[Server locks attempt, timestamps report and counts violations]
    Log --> Count{Third violation?}
    Count -->|No| Warn[Warning 1 or 2 and fullscreen prompt if needed]
    Warn --> Attempt
    Count -->|Yes| D[DISQUALIFIED with saved answers and no restart]
    D --> Head[Assigned Event Head reviews results and requests a retest]
    Head --> Alert[Email Admin with attempt and reason]
    Alert --> Review[Admin reviews timeline in Retest Requests]
    D -->|Admin override| Review
    Review -->|Reject| Closed[Keep disqualification]
    Review -->|Approve| Reserve[Reserve one linked replacement and keep original history]
    Reserve --> Enter
    Closed & Reserve --> Result[Email decision to student]
```

The server enforces state transitions and prevents duplicate decisions. Device shortcuts, developer tools and operating system screenshots are only detectable where the browser exposes them. For a different sitting use the live monitor to reassign to a suitable test.

## Email delivery

```mermaid
flowchart LR
    Source[Code, invitation, confirmation, decision or message] --> Commit[After successful write]
    Changes[Registration batch or retest request] --> Summary[After commit send summary to ADMIN_EMAIL]
    Summary --> Render
    Commit --> Render[Shared BOOTFETE HTML and plain text]
    Render --> SMTP[Authenticated SMTP with STARTTLS]
    SMTP -->|Transient transport failure| Retry[One retry]
    Retry --> Log
    SMTP -->|Sent or permanent failure| Log[Audit outcome without message body or code]
    Log -->|Failed non-alert email| Failure[Sanitized alert to ADMIN_EMAIL with no recursive retries]
    Log --> State[Update delivery status where applicable]
    State -->|Failed invitation| Manual[Admin retries after cooldown]
```

A successful send means SMTP accepted the message. A worker interruption may require a fresh send. There is no persistent mail queue. See the [handoff](BOOTFETE_HANDOFF.md) for deployment and test commands.
