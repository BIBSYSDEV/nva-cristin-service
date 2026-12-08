# Clinical trial (KBS)

Reporting of clinical treatment studies (kliniske behandlingsstudier, KBS): which projects qualify
as clinical trials, and how many participants each organization has included in each period.

## Terms

| Term          | Meaning                                                                                |
| ------------- | -------------------------------------------------------------------------------------- |
| ClinicalTrial | The project as a clinical trial. One per project.                                      |
| Submission    | Inclusions per organization for one period, with a status. One per project per period. |
| Inclusion     | Number of participants included at one organization during one period.                 |
| Period        | Period identified by a year such as `2026`                                             |
| Version       | Version of entity, including the caller                                                |

## Endpoints

| Method | Body                                                                     | Path                                                      | Handler                     | Service method                                                |
| ------ | ------------------------------------------------------------------------ | --------------------------------------------------------- | --------------------------- | ------------------------------------------------------------- |
| GET    | [response](#clinical-trial-response)                                     | `/project/{identifier}/clinical-trial`                    | `FetchClinicalTrialHandler` | `ClinicalTrialService.find(projectIdentifier)`                |
| POST   | [request](#clinical-trial-request), [response](#clinical-trial-response) | `/project/{identifier}/clinical-trial`                    | `SaveClinicalTrialHandler`  | `ClinicalTrialService.save(clinicalTrialWrite)`               |
| PUT    | [request](#clinical-trial-request), [response](#clinical-trial-response) | `/project/{identifier}/clinical-trial`                    | `SaveClinicalTrialHandler`  | `ClinicalTrialService.save(clinicalTrialWrite)`               |
| GET    | [response](#submission-response)                                         | `/project/{identifier}/clinical-trial/{periodIdentifier}` | `FetchSubmissionHandler`    | `SubmissionService.find(projectIdentifier, periodIdentifier)` |
| POST   | [request](#submission-request), [response](#submission-response)         | `/project/{identifier}/clinical-trial/{periodIdentifier}` | `SaveSubmissionHandler`     | `SubmissionService.save(submissionWrite)`                     |
| PUT    | [request](#submission-request), [response](#submission-response)         | `/project/{identifier}/clinical-trial/{periodIdentifier}` | `SaveSubmissionHandler`     | `SubmissionService.save(submissionWrite)`                     |
| POST   | no body                                                                  | `/period/{identifier}`                                    | `SavePeriodHandler`         | `PeriodService.save(period, user)`                            |
| GET    | [response](#list-periods-response)                                       | `/period`                                                 | `ListPeriodsHandler`        | `PeriodService.list(user)`                                    |
| GET    | [response](#fetch-period-response)                                       | `/period/{identifier}`                                    | `FetchPeriodHandler`        | `PeriodService.find(periodIdentifier, user)`                  |

The project paths are served under the `cristin` base path, the period path under its own
`clinical-trial` base path and its own OpenAPI document, `docs/clinical-trial-swagger.yaml`.

A write is one command: `ClinicalTrialWrite` / `SubmissionWrite`, built by the handler from the
entity, version , action and the caller.

POST creates: no `If-Match`, `409` if the resource exists. PUT updates: `If-Match` required, `428`
when it is missing, `412` when it does not match, `404` when the resource does not exist. Every
response carries the current version in `ETag`.

### Changes to existing endpoints

`GET /project/{identifier}` (`FetchCristinProjectHandler`) and `GET /project`
(`QueryCristinProjectHandler`) gain one field, see [GET project](#get-project). It is derived from
the project payload itself.

## Bodies

### GET project

Existing project response, with two new fields:

```json
{
  "type": "Project",
  "id": "https://api.nva.unit.no/cristin/project/987654",
  "clinicalTrialEligible": true,
  "clinicalTrial": "https://api.nva.unit.no/cristin/project/987654/clinical-trial"
}
```

`clinicalTrial` is the link to the clinical trial of an eligible project, present whether or not
anything has been saved there yet. Both fields are omitted when the project is not eligible.

### Clinical trial request

```json
{ "reportable": "Yes" | "No" | "Postponed" }
```

### Clinical trial response

```json
{
  "type": "ClinicalTrial",
  "@context": "https://bibsysdev.github.io/src/project-context.json",
  "id": "https://api.nva.unit.no/cristin/project/987654/clinical-trial",
  "project": "https://api.nva.unit.no/cristin/project/987654",
  "reportable": "Yes",
  "submissions": [
    {
      "type": "Submission",
      "id": "https://api.nva.unit.no/cristin/project/987654/clinical-trial/2026",
      "period": "https://api.nva.unit.no/clinical-trial/period/2026",
      "status": "Submitted"
    },
    {
      "type": "Submission",
      "id": "https://api.nva.unit.no/cristin/project/987654/clinical-trial/2025",
      "period": "https://api.nva.unit.no/clinical-trial/period/2025",
      "status": "Reported"
    }
  ]
}
```

Submissions are listed without their inclusions; a submission is read in full through its own GET.

### Submission request

```json
{
  "inclusions": [
    {
      "institution": "https://api.nva.unit.no/cristin/organization/185.0.0.0",
      "count": 9
    }
  ]
}
```

### Submission response

```json
{
  "type": "Submission",
  "@context": "https://bibsysdev.github.io/src/project-context.json",
  "id": "https://api.nva.unit.no/cristin/project/987654/clinical-trial/2026",
  "project": "https://api.nva.unit.no/cristin/project/987654",
  "period": "https://api.nva.unit.no/clinical-trial/period/2026",
  "status": "Submitted",
  "inclusions": [
    {
      "type": "Inclusion",
      "institution": "https://api.nva.unit.no/cristin/organization/185.0.0.0",
      "count": 9
    }
  ]
}
```

### Fetch period response

The current version is returned as an `ETag` header. There is no conditional request that consumes
it yet.

```json
{
  "type": "Period",
  "@context": "https://bibsysdev.github.io/src/project-context.json",
  "id": "https://api.nva.unit.no/clinical-trial/period/2026",
  "identifier": "2026"
}
```

### List periods response

Any authenticated caller may list or read a period; only an application admin may create one.

```json
{
  "type": "PeriodList",
  "@context": "https://bibsysdev.github.io/src/project-context.json",
  "id": "https://api.nva.unit.no/clinical-trial/period",
  "periods": [
    {
      "type": "Period",
      "id": "https://api.nva.unit.no/clinical-trial/period/2026",
      "identifier": "2026"
    }
  ]
}
```

## Storage

| Type             | PK                                | SK                     | Attributes                                                        |
| ---------------- | --------------------------------- | ---------------------- | ----------------------------------------------------------------- |
| ClinicalTrial    | `PROJECT#987654`                  | `CLINICAL_TRIAL`       | `type`, `reportable`, `version`, `modifiedDate`                   |
| Submission       | `PROJECT#987654`                  | `SUBMISSION#2026`      | `type`, `status`, `inclusions[]`, `version`, `modifiedDate`       |
| ProjectApprovals | `PROJECT#987654`                  | `APPROVALS`            | `type`, `approvals[]`, `version`, `modifiedDate`                  |
| Period           | `PERIOD`                          | `2026`                 | `type`, `version`, `modifiedDate`                                 |
| Version          | `HISTORY#<entity PK>#<entity SK>` | `<version, 19 digits>` | `type`, `entityType`, `entity`, `actor`, `action`, `modifiedDate` |

An entity row is written whole: the table owns `version` and `modifiedDate`, and an attribute the
entity does not carry is removed. A period has no status yet, so a submission is accepted whether or
not its period is open. The caller of a write is stored as a nested `actor` object, whose `type` says whether it was
a `User`, a `Client` or the `System`.

Every write raises `version` on the entity and writes one Version item in the same transaction.
Version items live in their own partition, keyed by the version, so a query on the entity's
partition returns live rows only.
Version items are the audit trail of who changed reported numbers; nothing in this API reads them,
and they are never pruned.

Listing every submission in a period, which the admin output needs, is not part of this feature. It
cannot be answered by this key layout and needs an index on `PERIOD#<period>` / `PROJECT#<identifier>`.

## Rules

- Eligible = `healthProjectData.type` is `Drugstudy` or `Otherclin`, and the project either has an
  approval with status `Approved` or at least one linked approval. Calculated on read, never
  stored. On the single project GET and on the hits of the project search. Linked approvals are
  read from the table only on the single project GET, so search hits judge eligibility on Cristin
  approvals alone.
- Inclusions: each organization takes part in the project, at most once, `count` >= 0; all in one
  call, replacing the inclusions already saved for the period. An organization left out of the call
  has reported nothing, which is not the same as a `count` of 0. Persisted organization is
  identifier, not uri.
- A period is `OPEN` or `CLOSED`. A submission is written only while its period is `OPEN`, `409`
  otherwise. The clinical trial is not period-scoped and is written either way.
- A submission is `Submitted`, `Reported` or `Withdrawn`, set by the service, never by the request:
  `Submitted` while its period is `OPEN`, `Reported` once the period is closed and delivered to the
  admin output, `Withdrawn` once the clinical trial stopped being reportable.
- Writing a clinical trial or a submission requires the caller to be the project's manager: a
  `contributors[]` entry whose `roles[].type` is `ProjectManager` and whose `identity.id` is the
  caller's person. User with access right AccessRight.CLINICAL_TRIAL_ADMIN is allowed to write ClinicalTrial and Submission as well. `UpdateProjectResourceAccessCheck` in `cristin-project` already makes that check
  for project update.
- Only Norwegian institutions report inclusions
- Project manager submits 0 if there were no inclusion in period. Count can not be null. Not submitted (empty list) is considered as not reported
- `GET` of clinical trial in a period with no submission: `NOT_SUBMITTED` status in response
- `reportable` may change from `Yes` to `No` when submission carries inclusions. In that case submission gets retracted.
- `reportable` is `Yes`, `No` or `Postponed`. `Postponed` means the project is a clinical trial that
  reports nothing for now, and the question is put to the project manager again. It carries no
  period: it stands until the manager answers `Yes` or `No`.
- The four states the client renders from are: no clinical trial saved (`404`), ask; `Postponed`,
  ask again; `Yes`, offer the submission; `No`, offer nothing.
- A submission is written only while `reportable` is `Yes`, `409` otherwise.
- Writing `reportable` as `No` or `Postponed` withdraws the project's submitted submissions, in the
  same transaction. Inclusions are kept, a `Reported` submission is never touched, and a project
  with nothing submitted only has its decision changed. Saving the submission again while
  `reportable` is `Yes` submits it.
- The withdrawal is not period-scoped yet. A period carries no status, so nothing says which period
  is open, and every submitted submission of the project is withdrawn rather than one chosen by a
  period ordering the data does not guarantee. Scoping it to the open period waits for the period
  status.

**Submission transitions when Clinical Trial status changes during open period**

| Submission in open period | YES → NO                                       | YES → POSTPONED                                | NO → YES                                                      | NO → POSTPONED            | POSTPONED → YES                                               | POSTPONED → NO            |
| ------------------------- | ---------------------------------------------- | ---------------------------------------------- | ------------------------------------------------------------- | ------------------------- | ------------------------------------------------------------- | ------------------------- |
| None                      | Only the decision changes                      | Only the decision changes                      | Only the decision changes; the project manager can now submit | Only the decision changes | Only the decision changes; the project manager can now submit | Only the decision changes |
| SUBMITTED                 | → WITHDRAWN in the same write; inclusions kept | → WITHDRAWN in the same write; inclusions kept | –                                                             | –                         | –                                                             | –                         |
| WITHDRAWN                 | –                                              | –                                              | Stays WITHDRAWN; saving or delivering restores it             | Stays WITHDRAWN           | Stays WITHDRAWN; saving or delivering restores it             | Stays WITHDRAWN           |
| REPORTED                  | Never touched                                  | Never touched                                  | Never touched                                                 | Never touched             | Never touched                                                 | Never touched             |

## Open questions

1. The admin side closing a period writes `Reported` with no user behind it. Does the command take
   a system actor, or does that write go another way?
2. The project context is served from `bibsysdev.github.io` today. Is the versioned
   `/cristin/project/context/{version}` plus `/cristin/project/ontology#` hosting landing before this
   feature, and should the examples use it instead?
