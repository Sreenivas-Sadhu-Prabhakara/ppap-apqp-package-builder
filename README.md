# PPAP/APQP Package Builder

A free, local tool for auto-component suppliers that holds all eighteen PPAP elements of a part with **revision control**, **enforces the submission level**, catches records made against an old engineering change level, and **compiles a complete, indexed package** per part and customer.

Part of [Open MSME](https://sreenivas-sadhu-prabhakara.github.io/openmsme/) — open-source tools for micro and small businesses in India and the Philippines. Explainer: <https://sreenivas-sadhu-prabhakara.github.io/ppap-apqp-package-builder/>

## What it does

A PPAP submission bundles up to eighteen elements — warrant, FMEAs, control plan, MSA, dimensional results, material certificates — across chaotic folders and revisions. An incomplete or mis-revisioned pack gets rejected and delays payment. This tool:

- **Holds one package per customer part number and engineering change level**, with all eighteen elements.
- **Controls revisions** per element: drafts and releases, unique revision labels, append-only history, and a release dated before the current revision is refused — so the current revision is always the newest released document.
- **Enforces the submission level** (1–5): each element is S (submit to customer) or R (retain at supplier, available on request). Retained still means *on file*: a retained element with nothing released blocks. At level 4 every element must have the customer's S/R decision recorded. Any element can be overridden per package for customer-specific requirements.
- **Blocks mis-revisioned records**: every record is checked against the part's engineering change level. Change the part to a new level and every record not re-issued lights up.
- **Allows "not applicable" only for conditional elements, and only with a reason**, printed on the index.
- **Compiles the package**: a printable index sheet (warrant first, then submitted elements with tab numbers, then retained, then not applicable — each with rev, date, change level and where the document is kept), and the same index as CSV.
- **Records submissions**: freezes which revision of each element went out, refuses while the package has blockers or the previous submission still awaits the customer, and records the disposition (approved, interim approval, rejected).

## Who it's for

Tier-2/3 auto-component suppliers — machine shops, forgers, casters, press shops, moulders — assembling PPAP binders for OEM or tier-1 customers, usually with one quality engineer and a shared drive.

## The named rules it implements

| Rule | Source |
| --- | --- |
| The eighteen PPAP elements, the five submission levels (level 3 default), the reasons for submission on the warrant | AIAG *Production Part Approval Process (PPAP)*, 4th edition |
| Default S / R / * per element per level | The retention/submission table as commonly reproduced from the PPAP 4th edition — **editable per element**, check your customer's manual |
| Customer-defined requirements govern product approval | IATF 16949:2016, clause 8.3.4.4 (product approval process) |
| Customer-specific requirements override defaults | Your customer's supplier quality manual / CSRs (per-element override; element 17) |
| Record change level must match the part's change level; warrant must not predate the records behind it | This tool's own consistency checks (labelled as such) |

The full matrix is in [`Element.java`](src/main/java/openmsme/ppap/domain/Element.java) and on the explainer page.

## Install and run

Java 21+ and Maven. No runtime dependencies — the JDK's built-in `com.sun.net.httpserver` only; JUnit 5 is test scope.

```sh
mvn -q package
java -jar target/ppap-apqp-package-builder.jar
# options
java -jar target/ppap-apqp-package-builder.jar -addr 127.0.0.1:8137 -data ~/ppap.json
# tests
mvn -q test
```

Open <http://127.0.0.1:8080/>.

| Flag | Default | Meaning |
| --- | --- | --- |
| `-addr` | `127.0.0.1:8080` | Address to listen on (loopback only by default). |
| `-data` | `./ppap-apqp-package-builder-data.json` | The local data file. |

Data lives in that one JSON file, written atomically with owner-only permissions; a refused change is rolled back. **No document is uploaded or stored** — each revision holds a reference to where the document is kept. No outbound network calls of any kind.

Layout: `src/main/java/openmsme/ppap/domain` (pure rules, no I/O) · `src/main/java/openmsme/ppap/app` (JSON, file store, HTTP server) · `src/main/resources/web` (UI) · `docs/` (GitHub Pages explainer).

## Scope and accuracy

- A checklist and revision-control aid, **not** a QMS and not the AIAG manual. It does not reproduce the AIAG warrant or report forms.
- It does **not** calculate Ppk/Cpk or gauge R&R — record those studies as elements 11 and 8. It does not plan APQP phases or timing, despite the name: it builds the PPAP package that APQP ends in.
- The **bulk material requirements checklist** is not modelled.
- The default S/R matrix is as commonly reproduced from the PPAP 4th edition; confirm against the current manual and your customer's requirements and override where they differ.
- One user on one machine; no multi-user locking beyond the single process. No customer-portal integration.
- Binder order (warrant first) is a convention; tab numbers cover submitted items only.
- It knows only what you typed in: a record labelled or dated wrongly stays wrong.

MIT licensed.
