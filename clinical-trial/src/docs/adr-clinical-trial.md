# ADR: Clinical trial (KBS) reporting

- Feature description: `clinical-trial.md`

## Decisions

1. **ClinicalTrial is the whole trial; Submission is one period.** One ClinicalTrial per project, one
   Submission per project per period. "Period" and "report" are already taken (the shared window and
   the admin's output), so the per-period object is a submission.
2. **POST creates and PUT updates, instead of a single upsert.** POST needs no ETag and returns 409 if
   the resource exists; PUT always requires `If-Match` (428 if missing, 412 on mismatch). One method
   for both would either let a missing `If-Match` silently create or overwrite, or require an
   exception to the "every PUT requires `If-Match`" rule.
3. **POST and PUT on the item path, although the service elsewhere creates with POST on a collection
   and updates with PATCH on an item.** The clinical trial and the submission are singletons whose
   identity is the project and the period in the path, so there is no collection to post to, and
   PATCH would need merge semantics for `inclusions`, which are always written in full.
4. **One `save` per entity in the service and repository.** The handler maps the method to the
   command: POST -> `create` (condition `attribute_not_exists`), PUT -> `update` with the `If-Match`
   version (condition `version = :expected`).
5. **`version` is both the optimistic lock and the ETag.** One counter on the item, raised by every
   write, served as `ETag` and required back in `If-Match`. A separate revision or timestamp token
   would be a second thing to keep in step with the condition expression.
6. **`status` is server-controlled.** The request carries inclusions only. A client that could send
   `Reported` could mark its own numbers delivered before the admin output ran.
7. **A write is a command carrying the caller, not the entity.**
   `save(SubmissionWrite)`: the expected version is a
   precondition, not state of the entity, and the caller has to reach the Version item for the audit
   to answer "who". `action` field - create and update are the two factories on the command, so
   the condition expression decides. The caller is an `Actor` of the persistence module, built
   from `RequestInfo` by `RequestActor` and passed in by the handler. Jackson discriminates
   `User`, `Client` and `System` on a `type` attribute, so a stored actor reads back as the kind
   that wrote it. A `Client` carries `clientType`, `Backend` or `ThirdParty`: one token can hold
   both scopes, so the audit records which kind of machine called rather than the raw scope.
8. **A submission is written only while `reportable` is `Yes`.** `No` and `Postponed` both mean the
   project reports nothing, so `SubmissionService` reads the trial it already had to look up and
   answers `409` instead of accepting inclusions that nothing would deliver.
9. **A trial that stops being reportable withdraws its submitted submissions, in the write that
   stops it.**
10. **The withdrawal is not period-scoped yet.** The clinical-trial write carries no period and a
    period row carries no status, so nothing names the open period. The write withdraws every
    submitted submission of the project rather than picking one by an ordering the identifiers do
    not guarantee, and the scoping is added once the period has a status.
11. **A linked approval is an `ApprovalIdentifier`, not a URI.** The row stores the bare uuid of
    `https://<host>/approval/<uuid>`, so the host never reaches the table and an environment move
    does not rewrite stored rows. The type mirrors `CustomerIdentifier` and moves to the identifiers
    library once it has settled; it cannot implement `UriIdentifier` here, because that interface is
    sealed to the three identifiers the library already ships.
12. **A reporting period is written by an application admin.** The identifier is the row's
    key and there is no delete, so it must be validated on input; wider formats can be allowed later
    without leaving unreachable rows behind.
13. **The period is served by its own API, under the `clinical-trial` base path.** A period
    is not a sub-resource of a project or cristin, so it does not belong under `/cristin/project`.
14. **Periods are listed, newest first, and read by any authenticated caller.** The list is one
    query on the constant `PERIOD` partition.
15. **A project is clinical-trial eligible only while it runs during the open reporting period.**
    The period is the four digit year in `REPORTING_PERIOD`, and its bounds are derived from that
    year rather than written as dates, so moving the period is a configuration change. A project
    qualifies when it overlaps the period at all: it starts before the period closes and ends on or
    after it opens. Requiring both dates inside the period would exclude every trial that runs
    across a year end, which is most of them. A project missing either date does not qualify, so an
    incomplete record never becomes reportable by accident.
16. **The organizations that may report inclusions are served on the clinical trial, and derived
    per request.** The clinical trial carries them rather than the submission: the submission
    answers `404` before the first report of a period. They are the organizations the
    project's managers and local project managers are affiliated with, reported by the project
    manager; a participant's institution is not served. They are one per institution and always
    at its top level,
    because an inclusion counts participants per institution and two units of one institution
    would otherwise be reported twice; only `country` `NO` is kept.
