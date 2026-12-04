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
8. **Access is a set of `Grant` on the `Actor`, not a check per caller kind.**
   `ClinicalTrialAccess` takes an `Actor` and asks only which grants it holds, so one allow-list
   per operation covers every kind of caller. A `User` carries its grants, mapped from access
   rights by `RequestActor`, and gains `ProjectManager` when it manages the project. A `Client`
   derives them from its `clientType` instead of storing them: `Backend` holds `BackendClient`,
   which every allow-list accepts, and `ThirdParty` holds none, so a client the token marks as
   third party gets 403 wherever a grant decides. Holding the backend scope is itself the
   authorisation, so a token carrying both scopes is `Backend` and writes, as decision 7 already
   settled for the audit label. Stored actors keep the format they had, because the derived
   grants are not persisted.
9. **A linked approval is an `ApprovalIdentifier`, not a URI.** The row stores the bare uuid of
   `https://<host>/approval/<uuid>`, so the host never reaches the table and an environment move
   does not rewrite stored rows. The type mirrors `CustomerIdentifier` and moves to the identifiers
   library once it has settled; it cannot implement `UriIdentifier` here, because that interface is
   sealed to the three identifiers the library already ships.
