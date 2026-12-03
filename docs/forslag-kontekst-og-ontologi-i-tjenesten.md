# Forslag: server JSON-LD-kontekst og ontologi fra denne tjenesten

Status: forslag til diskusjon. Ingenting av dette er implementert.
Bakgrunn: https://sikt.atlassian.net/browse/NP-52021

## Kort fortalt

Vi foreslår at tjenesten selv serverer JSON-LD-kontekstene for typene den eier, og etter hvert ontologien for de samme begrepene. I dag ligger filene i fellesrepoet `BIBSYSDEV/bibsysdev.github.io` og vedlikeholdes uavhengig av koden.

Akutte endringer i kontekst og ontologi gjøres fortsatt i fellesrepoet til forslaget er behandlet. For `active` og `replacedBy` har vi valgt å la den felles konteksten stå urørt: ingen konsument leser feltene via JSON-LD i dag, og publication-api henter konteksten ved kjøring, så en feil der rammer ekspanderingen i alle miljøer.

Forslaget erstatter skissen i åpent spørsmål 2 i `clinical-trial/src/docs/clinical-trial.md`, som nevner `/cristin/project/context/{version}` og `/cristin/project/ontology#`. Den skissen har `cristin` i stien, én rute per entitet og et eget navnerom per entitet.

## Problemet i dag

- Modellen og konteksten endres hver for seg. PR #531 la `active` og `replacedBy` på `Organization`, mens `organization-context.json` ikke kjente til dem. Klienter som ekspanderer JSON-LD, mister da feltene uten at noe feiler.
- Kontekstene bor flere steder. Finansiering har to kilder: `FundingSource` legger inn `funding_context.json` fra ressursene i tjenesten, mens `ListFundingSourcesHandler` peker på `funding-context.json` i fellesrepoet.
- Konteksten er ikke versjonert. En endring i fellesrepoet gjelder alle miljøer og alle konsumenter samtidig.
- Ontologien stemmer ikke med konteksten. `organization-context.json` peker på `https://nva.sikt.no/ontology/publication#hasPart`, mens `organization-ontology.ttl` definerer `hasPart` under `https://bibsysdev.github.io/src/organization-ontology.ttl#`. Ontologifila har bare denne ene egenskapen.
- Flere svar herfra peker på kontekster som ikke finnes, for eksempel `https://example.org/person-search-context.json`.

## Forslaget

### Kontekst

- `GET /context/{type}` gir siste versjon av konteksten for en type, for eksempel `organization`.
- `GET /context/{type}/{version}` gir en bestemt versjon.
- Svaret har `Content-Location` som peker på den konkrete versjonen.
- Ukjent type eller versjon gir 404.

Dette er én Lambda og to ruter, uansett hvor mange typer tjenesten har. En ny type er en ny ressursfil.

Mønsteret er hentet fra `approvals` i `nva-handle-service`, der `FetchVersionedDocumentHandler` laster versjonerte dokumenter fra ressursfiler. Forskjellen er at vi har én kontekst per type, fordi person, organisasjon, prosjekt og finansiering har overlappende nøkler som `labels` og `name`.

### Ontologi

- `GET /ontology` og `GET /ontology/{version}` gir ontologien som Turtle.
- Samme handler gjenbrukes.

Dette steget bør vente til noen faktisk bruker ontologien. JSON-LD-prosessorer henter bare konteksten.

### Regler vi vil holde fast ved

- Term-IRI-ene er faste og like i alle miljøer. De bygges ikke fra `API_HOST`. Her avviker vi fra `approvals`, som eier sitt eget vokabular.
- Delte begreper som `Person`, `Organization` og `partOf` beholder dagens IRI-er under `https://nva.sikt.no/ontology/publication#`. `partOf` brukes i SPARQL i publication-api.
- Adressen til konteksten bygges ved lesing fra vert og basesti. Den lagres ikke.
- Ingen `cristin` i stier, klassenavn eller filnavn for det nye, slik at det tåler et bytte av basesti.

## Hvorfor vi tror dette er lurt

- Modell og kontekst rulles ut sammen. Et nytt felt og definisjonen av det kommer i samme PR, og en test kan feile hvis et felt mangler i konteksten.
- Konsumenter kan låse seg til en versjon og oppgradere når de er klare.
- Konteksten følger miljøet. En endring kan prøves i dev og test før den når prod.
- Antall endepunkter er konstant. Det blir ikke en ny Lambda per entitet.
- Det passer med retningen videre. Skal tjenesten bli en masterdata-tjeneste med ny basesti, og kanskje også eie customer, er den den naturlige eieren av de delte begrepene.
- Eierskapet blir tydelig. I dag er det uklart hvem som har ansvar for filene i fellesrepoet.

## Hva vi ikke foreslår

- Én felles kontekst for alle typer. Like nøkler betyr ulike ting i ulike typer.
- At andre tjenester importerer kontekstene herfra som hovedregel. De bør peke på person og organisasjon med id, og eie sin egen kontekst. Det som må være felles, er IRI-ene.
- Å flytte delte begreper ut av publication-navnerommet nå. Navnet er misvisende, men IRI-ene ligger i lagrede dokumenter, indekser og SPARQL i flere tjenester.

## Foreslåtte steg

| Steg | Innhold | Anslag |
|---|---|---|
| 1 | Generell versjonert dokument-handler og `GET /context/{type}` med `organization` som første type | 150 linjer |
| 2 | Avklar hvordan publication-api og NVI laster kontekster | ingen kode |
| 3 | Bytt `@context` i organisasjonssvarene til det nye endepunktet | 40 linjer |
| 4 | Flytt inn flere typer: person, prosjekt og finansiering. For finansiering samles de to kildene til én | én ressursfil per type |
| 5 | `GET /ontology` når det finnes en konkret bruker | 120 linjer |

## Risiko og åpne spørsmål

- Vi har ikke undersøkt hvordan publication-api og NVI laster kontekster: JSON-LD-versjon, hurtiglagring og om dagens adresse er hardkodet. Steg 3 avhenger av dette.
- Adressen til konteksten blir ulik per miljø. Konsumenter som sammenligner `@context` som tekst, vil merke det.
- Hver ekspandering hos en konsument blir et kall hit. Endepunktet bør ha lang hurtiglagring.
- Vi vet ikke hvor publication-navnerommet vedlikeholdes i dag, eller om det finnes en beslutning om felles ontologi i `nva-architecture`.
- Et nøytralt navnerom for kjernebegrepene er en egen arkitektursak på tvers av teamene.
- Et bytte av basesti fra `/cristin` endrer id-ene til alle entiteter. Det er et større arbeid enn kontekstene og er ikke en del av dette forslaget.
