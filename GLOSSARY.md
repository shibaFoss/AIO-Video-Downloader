# TubeAIO NextGen (KT)

The vocabulary of downloading and media handling in this app. One canonical term per
concept. When a term here is used in a ticket, a test name or a commit message, it means
what it says here.

Seeded 2026-12-01 from the strings and classes actually in the tree
(`app_strings_v1.xml`, `FileExtensions`, `DownloaderUtils`, `URLDomains`). It is early:
**only add a term once the code uses it**, and do not invent language the project does not
use.

## Downloading

**Download**:
A single transfer the app performs for the user.
_Avoid_: Job, Task, Fetch, Transfer

**Download part**:
One parallel segment of a download. The number of parts is chosen from the file size and
the user's premium status.
_Avoid_: Chunk, Segment, Thread, Split

**Catalog directory**:
The destination folder a download is filed into, chosen automatically rather than by the
user. Governed by `applySmartCatalogDirectory`.
_Avoid_: Target folder, Output path, Save location

**Catalog category**:
One of the kinds a catalog directory holds: images, videos, sounds, documents, programs,
archives, others. Drives `folder_*` and `label_*` strings.
_Avoid_: Type, Kind, Genre, Extension

**Filename conflict**:
Two downloads wanting the same name in the same directory. Resolved by
`resolveFileNameConflict`; the result is a unique name from
`generateUniqueDownloadFileName`.
_Avoid_: Collision, Duplicate, Overwrite

**Media duration**:
The length of a media file, read from its metadata by `fetchMediaDuration`. Distinct from
a stream's advertised duration.
_Avoid_: Length, Runtime, Time

## Users

**Premium status**:
Whether the user is a premium account. Affects how a download is parallelised, and is read
from the user repository.
_Avoid_: Subscription, Tier, Plan level

## Sources

**Supported site**:
A host the app knows how to handle. `URLDomains` holds the domain data and `url_*` strings
hold the public addresses.
_Avoid_: Provider, Backend, Channel

**Online video format**:
A video format that exists only as a remote stream rather than a downloadable file — the
set in `FileExtensions.ONLINE_VIDEO_FORMATS`.
_Avoid_: Stream type, Codec, Quality

**User agent**:
The client identity sent with a request. This app keeps three: the download agent, the
mobile browser agent and the desktop browser agent.
_Avoid_: UA string, Client header, Identity

## File categories

**File category**:
The classification of a file by its extension — video, music, document, image, archive,
program. `FileExtensions` owns the lists and `ALL_DOWNLOADABLE_FORMATS` is their union.
_Avoid_: Media type, MIME type, Kind

> **Not yet in the glossary:** terms for the media library, the player and playback state.
> Those belong to the sibling project's vocabulary and none of that code exists here yet.
> Add them when the code lands, using the same `_Avoid_` discipline.
