<p align="center">
  <img src="assets/packo-logo.png" alt="Packo logo" width="420">
</p>

# Packo

[Android preview setup](app/README.md) · [Technical documentation (Turkish, PDF)](docs/Packo-Yazilim-Teknik-Dokumani.pdf)

**Peer-to-peer package pickup for university students.**

Packo is a mobile app concept that connects a student who cannot collect a package with a student who can collect it on their behalf. The two students coordinate an in-person handover and confirm receipt with a QR code.

**Project stage:** Early development. An Android app (Kotlin, Jetpack Compose) and a Kotlin backend (Ktor, PostgreSQL) support accounts, carrier matching, sharing package details, profile, history, credits and reports. Photos, meetings and QR handover are screens only.

[Current status](#current-status) · [Run locally](#run-locally) · [Product overview](#product-overview) · [Pickup workflow](#pickup-workflow) · [Handover verification](#handover-verification) · [Conceptual data model](#conceptual-data-model) · [Development plan](#development-plan) · [Working as a team](#working-as-a-team)

## Current status

| Area | State |
| --- | --- |
| Login and log out | Works with the backend (development test accounts). The session is stored encrypted on the phone. |
| Request or offer a pickup, carrier matching | Works with the backend. |
| Sharing package details after a match | Works with the backend. |
| Registration and password recovery | Screens only. |
| Home screen request list, parcel history, profile and settings | Screens with placeholder content, no backend. |
| Help center and FAQ | Screens in the app. |
| Package photo, cancelling, meeting and QR handover | Screens only. The photo stays on the phone and the QR code is a fixed image. |
| Credits, account standing, reports and appeals | Screens only, with sample content. |

## Run locally

Start the backend with Docker and JDK 17:

```bash
cd backend
docker compose up -d
DEV_MODE=true ./gradlew run
```

Then open the repository root in Android Studio and run the `app` configuration. Test accounts, tests and phone setup are covered in the [backend guide](backend/README.md) (Turkish) and the [Android guide](app/README.md).

| Folder | Contents |
| --- | --- |
| `app/` | Android app |
| `backend/` | API server, database migrations and backend tests |
| `docs/` | API contract, product brief and team documents |
| `assets/` | Logo |

## Meet the mascot

<p align="center">
  <img src="app/src/main/res/drawable-nodpi/match_mascots.png" alt="The blue Packo mascot holding a package next to a green mascot" width="300">
</p>

The Packo mascot appears throughout the app, from the welcome screen to the match screen, and on the app icon. The screens follow the [Figma design](https://www.figma.com/design/ZTXl5QEBWvjxZxYoy90YyP/package_app?node-id=0-1).

## Product overview

Classes, work, and limited pickup hours can make it difficult to collect a package on time. Students already ask in group chats whether someone is visiting the same carrier and can collect an additional package. Those conversations leave each pair to work out what to share, where to meet, and how to confirm receipt. Packo gives each pickup a shared record from the initial request to the handover.

| Participant | Responsibility |
| --- | --- |
| **Requester** | Opens a pickup request, shares the details required for collection, checks the package photo, and confirms receipt. |
| **Helper** | Offers to collect an additional package, records the pickup with a photo, and hands the package to the requester. |
| **Carrier or pickup point** | Determines whether a third party can collect the package and what authorization they need. |

For example, a student with a class during pickup hours can request help from another student who is already collecting a package from the same carrier. After checking the package photo, the requester can meet the helper on campus and confirm receipt in person.

## Pickup workflow

The design starts with two actions: requesting a pickup and offering to help. Packo matches the requester and helper automatically when they select the same carrier. Once matched, the requester shares the tracking number and any pickup code needed for collection with the helper.

```mermaid
flowchart TD
    R["Requester creates a pickup request"] --> M["Match by delivery company"]
    H["Helper offers to collect a package"] --> M
    M --> P["Requester shares pickup details with the helper"]
    P --> C["Helper collects the package and uploads a photo"]
    C --> V["Requester checks the package photo"]
    V --> S["Both students arrange a meeting"]
    S --> Q["Requester receives the package and scans the helper's QR code"]
    Q --> D["Transaction marked Delivered"]
```

A carrier match identifies a possible helper. Collection still depends on the rules of the pickup point. The photo helps the requester identify the package before the meeting.

### Meeting coordination prototypes

| | Version 1 | Version 2 |
| --- | --- | --- |
| **Propose a meeting** | Either student suggests a place and time in the transaction chat. | The helper enters a meeting place, date, and time in a structured proposal. |
| **Agree or change** | The students work out changes in the same conversation. | The requester confirms the proposal or sends a different arrangement. |
| **Handle delays** | A student sends an update in chat. | The mockup includes quick actions for arrival, a short delay, and rescheduling. |

Both versions appear in the design presentation. The choice between chat and structured proposals is open. [Product brief](docs/product-brief.md#meeting-coordination-prototypes)

## Handover verification

At the meeting, the helper displays a unique QR code for the handover. The requester scans it after taking possession of the package. A successful confirmation marks the transaction **Delivered**.

```mermaid
sequenceDiagram
    participant H as Helper
    participant R as Requester
    participant K as Packo

    H->>R: Hand over the package
    H->>K: Open the handover QR code
    K-->>H: Display a unique code
    H-->>R: Present the code
    R->>K: Scan the code to confirm receipt
    K-->>R: Show the transaction as Delivered
```

The carrier's pickup code is used at collection. The Packo QR code is used between the two students at handover. The team still needs to decide how to bind the QR code to a transaction, when it expires, how repeated scans are handled, and how a requester can confirm receipt when scanning is unavailable.

## Conceptual data model

The diagram names the records involved in the proposed workflow. It illustrates one active match per request or offer. Storage, field definitions, and match history remain design decisions.

```mermaid
erDiagram
    STUDENT ||--o{ PICKUP_REQUEST : creates
    STUDENT ||--o{ HELP_OFFER : makes
    PICKUP_REQUEST ||--o| PICKUP_MATCH : receives
    HELP_OFFER ||--o| PICKUP_MATCH : supports
    PICKUP_MATCH ||--o| COLLECTION_EVIDENCE : records
    PICKUP_MATCH ||--o| MEETING_ARRANGEMENT : coordinates
    PICKUP_MATCH ||--o| HANDOVER_CONFIRMATION : completes
```

- **Pickup request and help offer** capture the two sides of a carrier match.
- **Collection evidence** gives the requester a photo to check against their expected package.
- **Meeting arrangement** records the agreed place and time. Its interface depends on which prototype the team selects.
- **Handover confirmation** records the requester's receipt of the package.

### Privacy and accessibility

Pickup codes, package photos, and student details should be shared only with participants who need them for the transaction. The team needs to agree on which details to collect, how long to retain them, and how to handle labels that show extra personal information. Use fictional or redacted examples in issues, PRs, and screenshots.

Students should be able to navigate the workflow with assistive technology and confirm receipt when they cannot use a camera. See the [accessibility guidance](ACCESSIBILITY.md) and [security policy](SECURITY.md).

## Development plan

This proposed order takes the project from a design concept to a complete pickup scenario that the team can demonstrate with fictional packages.

| Milestone | Demonstration target |
| --- | --- |
| **Project foundation** | A teammate can clone the repo, follow the setup instructions, and run the app locally. |
| **Request and match** | Two test students select the same carrier, submit a request and an offer, and see the resulting match. |
| **Collection and meeting** | The helper adds a test package photo. The requester checks it, and both students agree on a meeting. |
| **Handover** | The requester scans the helper's code and the transaction reaches **Delivered** after a successful confirmation. |
| **Recovery and accessibility** | The team exercises a failed pickup, a missed meeting, an invalid scan, and a handover without camera access. |

Before implementation, confirm the pickup locations that allow delegated collection, decide how student eligibility is checked, and select a meeting prototype. The [product brief](docs/product-brief.md#decisions-before-implementation) tracks the open decisions.

## Working as a team

Everyone works from the same repository. Start each task from an updated `main`, make the change on a short-lived branch, and open a pull request back to `main`. Use [Issues](https://github.com/tahsinmert/acm431-packo/issues) to assign work and link the relevant issue in the PR.

```mermaid
flowchart LR
    I["Assigned issue"] --> B["Branch from main"]
    B --> P["Push branch and open PR"]
    P --> R["Teammate reviews"]
    R -->|Changes requested| P
    R -->|Approved| M["Squash and merge into main"]
```

### Clone the repository

Accept the GitHub collaborator invitation and authenticate with your GitHub account before cloning.

```bash
git clone https://github.com/tahsinmert/acm431-packo.git
cd acm431-packo
```

### Start a task

Use a descriptive branch name such as `feature/pickup-request`, `fix/handover-status`, or `docs/pickup-rules`.

```bash
git switch main
git pull --ff-only
git switch -c docs/pickup-rules
```

For this example, update the product brief, then stage that file and push your branch.

```bash
git add docs/product-brief.md
git commit -m "Document campus pickup rules"
git push -u origin docs/pickup-rules
```

On GitHub, open a PR targeting `main`, use the PR template to describe how you checked the change, and request a review from a teammate. After approval, use **Squash and merge** and delete the merged branch. See the [contribution guidelines](CONTRIBUTING.md).

## Project resources

| Resource | Where to go |
| --- | --- |
| Product decisions and the original design presentation | [Product brief](docs/product-brief.md) |
| Backend (Ktor + PostgreSQL), run and test instructions | [Backend README](backend/README.md) |
| Work planning, suggestions, and project questions | [Issues](https://github.com/tahsinmert/acm431-packo/issues) and [support](SUPPORT.md) |
| Contribution process and community expectations | [Contributing](CONTRIBUTING.md) and [code of conduct](CODE_OF_CONDUCT.md) |
| Accessibility feedback and private vulnerability reports | [Accessibility](ACCESSIBILITY.md) and [security policy](SECURITY.md) |

## License

Packo is licensed under the [MIT License](LICENSE).
