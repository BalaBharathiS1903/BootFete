# R06 · Registration and team links

**PENDING_EXTERNAL_VERIFICATION** for visibility and rotation policy. No identity, revocation or role rule changed.

RegistrationValidationService creates a random UUID v4 when creating a team, stores its hyphen-free form and returns it on the original website receipt only. ApprovalService passes the team capability to the existing confirmation workflow. The public SPA route /team/{accessToken} calls the corresponding public team handler. RegistrationService resolves that exact capability through the repository and excludes archived teams. The team code alone grants no private read.

The team view exposes the roster, including names, register numbers, academic data, email, visible usernames and leader designation. It includes team registration summaries and selected messages. It withholds phone numbers in this view. Possession confers access for that team. These links have no independent TTL or self-service rotation. Archiving disables access. The public history lookup requires matching email and register number and projects the matched participant's own status. This is weaker than OTP.

Tests cover an unknown link returning 404, archived link denial, original link access, a reused code without token reissue, matching member history and mismatched identifiers. Event Head question and registration actions are authorized through assigned event checks. Team page access grants no Event Head authority. The implementation uses a single capability lookup with no caller-selected second roster ID. This is not an exhaustive cross-tenant security certification.

Request owner decisions on whether all confirmation recipients should see the roster, whether to mask identifiers, whether to add expiry and rotation and whether history should require OTP. Before any change, plan replacement links and access recovery. The static server disables access logs for sensitive SPA routes and the gateway log omits URIs. Historical backups, browser history, upstream gateways and mailboxes require separate review.
