# Proposal: serve JSON-LD context and ontology from this service

Status: proposal for discussion. None of this is implemented.
Background: https://sikt.atlassian.net/browse/NP-52021

## In short

We propose that the service itself serves the JSON-LD contexts for the types it owns, and later the ontology for the same terms. Today the files live in the shared repository `BIBSYSDEV/bibsysdev.github.io` and are maintained independently of the code.

Urgent changes to context and ontology are still made in the shared repository until the proposal is decided. For `active` and `replacedBy` we chose to leave the shared context unchanged: no consumer reads the fields through JSON-LD today, and publication-api fetches the context at runtime, so a mistake there hits the expansion in all environments.

The proposal replaces the sketch in open question 2 in `clinical-trial/src/docs/clinical-trial.md`, which mentions `/cristin/project/context/{version}` and `/cristin/project/ontology#`. That sketch has `cristin` in the path, one route per entity and a separate namespace per entity.

## The problem today

- The model and the context change separately. PR #531 added `active` and `replacedBy` to `Organization`, while `organization-context.json` did not know about them. Clients that expand the JSON-LD then lose the fields without anything failing.
- The contexts live in several places. Funding has two sources: `FundingSource` embeds `funding_context.json` from the resources in the service, while `ListFundingSourcesHandler` points to `funding-context.json` in the shared repository.
- The context is not versioned. A change in the shared repository applies to all environments and all consumers at once.
- The ontology does not match the context. `organization-context.json` points to `https://nva.sikt.no/ontology/publication#hasPart`, while `organization-ontology.ttl` defines `hasPart` under `https://bibsysdev.github.io/src/organization-ontology.ttl#`. The ontology file only has this one property.
- Several responses from this service point to contexts that do not exist, for example `https://example.org/person-search-context.json`.

## The proposal

### Context

- `GET /context/{type}` returns the latest version of the context for a type, for example `organization`.
- `GET /context/{type}/{version}` returns a specific version.
- The response has a `Content-Location` header pointing to the concrete version.
- An unknown type or version gives 404.

This is one Lambda and two routes, no matter how many types the service has. A new type is a new resource file.

The pattern comes from `approvals` in `nva-handle-service`, where `FetchVersionedDocumentHandler` loads versioned documents from resource files. The difference is that we have one context per type, because person, organization, project and funding have overlapping keys such as `labels` and `name`.

### Ontology

- `GET /ontology` and `GET /ontology/{version}` return the ontology as Turtle.
- The same handler is reused.

This step should wait until someone actually uses the ontology. JSON-LD processors only fetch the context.

### Rules we want to keep

- The term IRIs are fixed and the same in all environments. They are not built from `API_HOST`. Here we differ from `approvals`, which owns its own vocabulary.
- Shared terms such as `Person`, `Organization` and `partOf` keep their current IRIs under `https://nva.sikt.no/ontology/publication#`. `partOf` is used in SPARQL in publication-api.
- The address of the context is built at read time from the host and the base path. It is not stored.
- No `cristin` in paths, class names or file names for the new code, so that it survives a change of base path.

## Why we think this is a good idea

- Model and context are rolled out together. A new field and its definition come in the same PR, and a test can fail if a field is missing from the context.
- Consumers can pin a version and upgrade when they are ready.
- The context follows the environment. A change can be tried in dev and test before it reaches prod.
- The number of endpoints is constant. There is no new Lambda per entity.
- It fits the direction ahead. If the service becomes a master data service with a new base path, and perhaps also owns customer, it is the natural owner of the shared terms.
- Ownership becomes clear. Today it is unclear who is responsible for the files in the shared repository.

## What we do not propose

- One shared context for all types. The same keys mean different things in different types.
- That other services import the contexts from here as a general rule. They should refer to person and organization by id, and own their own context. What must be shared is the IRIs.
- Moving shared terms out of the publication namespace now. The name is misleading, but the IRIs are in stored documents, indexes and SPARQL in several services.

## Suggested steps

| Step | Content | Estimate |
|---|---|---|
| 1 | Generic versioned document handler and `GET /context/{type}` with `organization` as the first type | 150 lines |
| 2 | Clarify how publication-api and NVI load contexts | no code |
| 3 | Switch `@context` in the organization responses to the new endpoint | 40 lines |
| 4 | Move in more types: person, project and funding. For funding the two sources are merged into one | one resource file per type |
| 5 | `GET /ontology` when there is a concrete user | 120 lines |

## Risks and open questions

- We have not examined how publication-api and NVI load contexts: JSON-LD version, caching and whether the current address is hard coded. Step 3 depends on this.
- The address of the context will differ per environment. Consumers that compare `@context` as text will notice.
- Every expansion at a consumer becomes a call to this service. The endpoint should have long caching.
- We do not know where the publication namespace is maintained today, or whether there is a decision about a shared ontology in `nva-architecture`.
- A neutral namespace for the core terms is a separate architecture matter across the teams.
- Changing the base path from `/cristin` changes the ids of all entities. That is a larger piece of work than the contexts and is not part of this proposal.
