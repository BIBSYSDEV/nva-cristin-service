# Clinical trial (KBS)

Reporting of clinical treatment studies (kliniske behandlingsstudier, KBS): which projects qualify
as clinical trials, and how many participants each organization has included in each period.

- **ClinicalTrial** — the project as a clinical trial. One per project.
- **Submission** — the project's report for one period: one `Inclusion` per participating
  organization, with a status. One per project per period.
- **Inclusion** — number of participants included at one organization during one period.
- **Period** — reporting window identified by a year such as `2026`. The open one is
  `CURRENT_PERIOD`.

## Endpoints

| Method | Request                | Response                | Path                                                      | Handler                     | Service method                                                       |
| ------ | ---------------------- | ----------------------- | --------------------------------------------------------- | --------------------------- | -------------------------------------------------------------------- |
| GET    | –                      | `ClinicalTrialResponse` | `/project/{identifier}/clinical-trial`                    | `FetchClinicalTrialHandler` | `ClinicalTrialService.find(projectIdentifier, actor)`                |
| POST   | `ClinicalTrialRequest` | no body                 | `/project/{identifier}/clinical-trial`                    | `SaveClinicalTrialHandler`  | `ClinicalTrialService.save(clinicalTrial, actor)`                    |
| PUT    | `ClinicalTrialRequest` | no body                 | `/project/{identifier}/clinical-trial`                    | `SaveClinicalTrialHandler`  | `ClinicalTrialService.save(clinicalTrial, actor)`                    |
| GET    | –                      | `SubmissionResponse`    | `/project/{identifier}/clinical-trial/{periodIdentifier}` | `FetchSubmissionHandler`    | `SubmissionService.find(projectIdentifier, periodIdentifier, actor)` |
| POST   | `SubmissionRequest`    | no body                 | `/project/{identifier}/clinical-trial/{periodIdentifier}` | `SaveSubmissionHandler`     | `SubmissionService.save(submission, actor)`                          |
| PUT    | `SubmissionRequest`    | no body                 | `/project/{identifier}/clinical-trial/{periodIdentifier}` | `SaveSubmissionHandler`     | `SubmissionService.save(submission, actor)`                          |
| GET    | –                      | `PeriodList`            | `/period`                                                 | `ListPeriodsHandler`        | `PeriodService.list()`                                               |
| GET    | –                      | `PeriodResponse`        | `/period/{identifier}`                                    | `FetchPeriodHandler`        | `PeriodService.find(periodIdentifier)`                               |
| POST   | –                      | no body                 | `/period/{identifier}`                                    | `SavePeriodHandler`         | `PeriodService.save(period, actor)`                                  |

The project paths are served under the `cristin` base path and documented in
[cristin-proxy-swagger.yaml](../../../docs/cristin-proxy-swagger.yaml); the period paths under
their own `clinical-trial` base path and
[clinical-trial-swagger.yaml](../../../docs/clinical-trial-swagger.yaml). Every schema name above
is greppable in one of the two.

- `GET` of a single entity answers `200` and carries that entity's current version in `ETag`,
  exposed to browsers through `Access-Control-Expose-Headers`. Collections carry no `ETag`.
- `POST` creates: no `If-Match`, `201` with no body, `409` when the resource already exists.
- `PUT` updates: `If-Match` required, carrying the `ETag` from the last `GET`, `204` with no body.
  `428` when `If-Match` is missing, `412` when it does not match, `404` when the resource does not
  exist.

`clinicalTrialEligible` is a field on the existing `Project` schema, derived from the project
payload itself and always present, `true` or `false`. Every endpoint returning a project serves it:
`GET /project/{identifier}`, `GET /project`, `POST /project` and
`GET /organization/{identifier}/projects`.

## Storage

| Type             | PK                                | SK                     | Attributes                                                        |
| ---------------- | --------------------------------- | ---------------------- | ----------------------------------------------------------------- |
| ClinicalTrial    | `PROJECT#987654`                  | `CLINICAL_TRIAL`       | `type`, `reportable`, `version`, `modifiedDate`                   |
| Submission       | `PROJECT#987654`                  | `SUBMISSION#2026`      | `type`, `status`, `inclusions[]`, `version`, `modifiedDate`       |
| ProjectApprovals | `PROJECT#987654`                  | `APPROVALS`            | `type`, `approvals[]`, `version`, `modifiedDate`                  |
| Period           | `PERIOD`                          | `2026`                 | `type`, `version`, `modifiedDate`                                 |
| Version          | `HISTORY#<entity PK>#<entity SK>` | `<version, 19 digits>` | `type`, `entityType`, `entity`, `actor`, `action`, `modifiedDate` |

An entity row is written whole: the table owns `version` and `modifiedDate`, and an attribute the
entity does not carry is removed. The caller of a write is stored as a nested `actor` object, whose
`type` says whether it was a `User`, a `Client` or the `System`.

Every write raises `version` on the entity and writes one Version item in the same transaction.
Version items live in their own partition, keyed by the version, so a query on the entity's
partition returns live rows only.
Version items are the audit trail of who changed reported numbers; nothing in this API reads them,
and they are never pruned.

Listing every submission in a period, which the admin output needs, is not part of this feature. It
cannot be answered by this key layout and needs an index on `PERIOD#<period>` /
`PROJECT#<identifier>`.

## Rules

**Eligibility**

- Eligible when all of these hold: the project is `ACTIVE`, it runs during the current period,
  `healthProjectData.type` is `Drugstudy` or `Otherclin`, and it has an approval with status
  `Approved` or at least one linked approval.
- Runs during the current period means it starts before the period closes and ends on or after the
  period opens. Overlapping is enough, since most trials run across a year end. A project missing
  either date is not eligible.
- The current period is the four digit year in `CURRENT_PERIOD`, and the bounds are derived from
  that year, so moving the period is configuration rather than a code change.
- Calculated on read, never stored. `ClinicalTrialEligibility` owns the rule.
- Linked approvals are read from the table only on the single project `GET`, so search hits judge
  eligibility on Cristin approvals alone.

**Access**

| Entity                    | Read                                                                     | Write                                                 |
| ------------------------- | ------------------------------------------------------------------------ | ----------------------------------------------------- |
| ClinicalTrial, Submission | project manager, clinical trial admin, application admin, backend client | project manager, clinical trial admin, backend client |
| Period                    | any authenticated caller                                                 | application admin                                     |

- The project's manager is a `contributors[]` entry whose `roles[].type` is `ProjectManager` and
  whose `identity.id` is the caller. It is derived per request from the project and never carried
  in the token, which is why period reads cannot be gated on it: a request that names no project
  has no project to recognise a manager from.
- Clinical trial admin is `MANAGE_CLINICAL_TRIALS_ALL`, application admin is `MANAGE_CUSTOMERS`.
  `UpdateProjectResourceAccessCheck` in `cristin-project` already makes the manager check for
  project update.

**Reportable**

- `Yes`, `No` or `Postponed`. `Postponed` means the project reports nothing for now and the
  question is put to the manager again; it carries no period and stands until the manager answers
  `Yes` or `No`.
- The client renders four states: no clinical trial saved (`404`), ask; `Postponed`, ask again;
  `Yes`, offer the submission; `No`, offer nothing.

**Submissions**

- Written only while `reportable` is `Yes`, `409` otherwise. The clinical trial itself is not
  period-scoped and is written either way.
- All inclusions arrive in one call and replace the inclusions already saved for the period. Each
  organization appears at most once, `count` is never null and `>= 0`.
- An organization left out of the call reported nothing, which is not the same as a `count` of `0`.
  An empty list is not a report.
- Organizations are persisted as identifiers, not URIs.
- `status` is set by the service, never by the request: `Submitted` on save, `Withdrawn` once the
  clinical trial stopped being reportable, `Reported` once the period has been delivered to the
  admin output.

**Withdrawal**

- Writing `reportable` as `No` or `Postponed` withdraws the project's submitted submissions in the
  same transaction. Inclusions are kept, a `Reported` submission is never touched, and a project
  with nothing submitted only has its decision changed.
- A withdrawn submission stays withdrawn when `reportable` goes back to `Yes`. Saving it again, or
  delivering it to the admin output, restores it.
- Not period-scoped yet: nothing says which period is open, so every submitted submission of the
  project is withdrawn rather than one chosen by a period ordering the data does not guarantee.

## Open questions

1. What context to use?
2. How to enforce "only Norwegian institutions report inclusions".
