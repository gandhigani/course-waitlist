Answers to your five questions. Update the design document only — no code.

One required course (P1): Confirmed as written.
Reject ineligible requesters (P2): Confirmed. An ineligible learner is not enrolled and does not join the waitlist.
Waiter who became ineligible (P3): Change to skip and remove. During promotion, an ineligible waiter is removed from the waitlist and the next waiter is tried, until a seat is filled or the waitlist is empty. They must request again later. Move "skip and retain" to the alternatives table, with the reason: simpler invariants, and a permanently ineligible learner can't stay in the queue indefinitely.
Open seat with no eligible waiter (P6): No longer needed. Under skip and remove, promotion ends with the seat filled or the waitlist empty, so a newcomer can only find an open seat when nobody is waiting. Delete P6, step 6, and the promoted field on AlreadyWaitlisted.
Waitlisted learner drops (P7): Allow it. Dropping while waitlisted removes the learner from the queue and returns a new LeftWaitlist result. Dropping when neither enrolled nor waitlisted still returns NotEnrolled.

Then make these consistent changes:

Rewrite I6 as: "If a seat is open, the waitlist is empty" (holds after every call).
Simplify the enroll pseudocode: no promotion step; seat open → enroll; full → waitlist.
Update the worked example in section 2, the result tables, the limitations list and the AC traceability table.
Consolidate steps 1–3 into at most 4 commits.
Confirm the POM sets Main-Class in the jar manifest so java -jar works.

Show me a diff summary of the design changes before applying them.
