# Parallel processing

A shared queue keeps its original counters, with optional activeBayCount. An occupied counter stores the current token; CALLED reserves the bay atomically, SERVING retains it, COMPLETED and NO_SHOW release it. The token retains its counterId for history. Online locks and service records are retained; walk-ins have no fabricated profile. Legacy single-lane calls remain available only when no parallel reservations exist in the queue. The administrator must deploy the verified bay-management baseline first.

The call-next dialog queries the earliest waiting token and displays available bays, prioritizing the operator's assigned bays. Selection is manual; the server checks bay compatibility and membership, and a stale/conflicting selection is rejected. Strict global FIFO and fully automatic routing are not enforced. Occupancy is refreshed on dashboard reload; no persistent realtime listener is added. Scheduled visits remain separate from the queue and do not reserve these occupancy locks. Coordinate scheduled and walk-in work operationally. Customer wait estimates are still approximate and not adjusted for parallel capacity.

The 320 baseline test cases are retained, plus 30 candidate tests. Production compiler, emulator and full Android build must be confirmed before deploy. Existing indexes may be required on live data. No paid backend or new dependency.


## Runtime evaluation correction
The first candidate compiled twice but failed seven emulator checks. The queue update now dispatches by status change, issuance sequence change or authenticated profile role before expensive transaction validation. The operator predicate caches profile and membership data; existing permissions, queue/token/bay coupling and lock requirements are retained. All 350 previous checks are retained with three additional regression checks (353 total). This is a candidate, not a verified production fix. Do not deploy until both compiler checks, all tests and the Android build pass.
