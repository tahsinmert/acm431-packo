# Packo product brief

Packo is a mobile app concept for university students who need help collecting a package. The design presentation shows examples of students using group chats to ask whether someone is already collecting from a particular carrier and can pick up another package. Packo gives each request a place to manage the match, collection, and handover.

## Participants

- **Requester** owns the package, asks for pickup, checks the collection photo, and confirms receipt.
- **Helper** offers to collect an additional package, records the pickup, and hands the package to the requester.

## Proposed workflow

| Step | What happens |
| --- | --- |
| Registration | Students sign up with personal and university details, then choose whether to request a pickup or offer help. |
| Matching | Packo automatically matches a requester and a helper who selected the same delivery company. |
| Pickup details | After matching, the requester shares the tracking number and any pickup code needed for collection with the matched helper. Third-party collection depends on the pickup location's rules. |
| Collection | The helper collects the package and uploads a photo of the label showing the tracking number and barcode. The requester checks the photo on the transaction page. |
| Meeting | The requester and helper agree on a place and time for the in-person handover. The prototypes explore two ways to do this. |
| Handover | The helper displays a unique QR code for the handover. The requester scans it after receiving the package, and the transaction is marked **Delivered**. |

The collection photo helps the requester identify the package. The QR scan confirms that the requester has received it.

## Meeting coordination prototypes

| Prototype | How students arrange the handover |
| --- | --- |
| **Version 1** | The requester and helper agree on a meeting place and time in a chat linked to the transaction. |
| **Version 2** | The helper proposes a meeting place, date, and time. The requester can confirm or propose a different arrangement. The mockup also shows quick actions for arrival, a short delay, and rescheduling. |

The presentation shows both prototypes. The meeting coordination approach remains an open product decision.

## Decisions before implementation

- **Pickup eligibility.** Confirm which campus pickup points and carriers allow third-party collection and what proof of authorization they require.
- **Student eligibility and matching.** Decide how to verify student affiliation and whether pickup location, availability, or collection windows should narrow a carrier match.
- **Package data.** Determine which signup fields and label details are necessary, who can view pickup codes and photos, and when those records should be removed.
- **Failed pickups and handovers.** Define how either participant cancels, how an uncollected request can be matched again, and how to handle an incorrect package or a missed meeting.
- **Receipt verification.** Define how the QR code is tied to the transaction, when it expires, how repeat scans are handled, and how a student can confirm receipt if scanning is unavailable.

## Design reference

[VCD 471.01 Interactive Design Studio presentation](https://www.canva.com/d/x2aC8tNKrkdhHDx), October 13, 2026. Slide 2 shows the group-chat examples, slides 3–5 describe the proposed workflow, and slides 6–7 show the two prototypes.
