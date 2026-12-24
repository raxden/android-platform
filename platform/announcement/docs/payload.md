[← platform-announcement](../README.md)

# Payload

This page describes the FCM message of an announcement. The data is untrusted, so the device checks every field in
`AnnouncementPayloadParser`.

## Message

A **data-only** message (no `notification` block). The payload is a JSON **string** in `data.payload`:

```json
{
  "message": {
    "topic": "radio_news",
    "data": { "payload": "{\"type\":\"announcement\",\"id\":\"podcasts_2027_01\",\"destination\":\"podcast\",\"target_id\":\"1234\",\"titles\":{\"en\":\"New podcasts\",\"es\":\"Podcasts nuevos\"},\"bodies\":{\"en\":\"Listen to the new shows.\",\"es\":\"Escucha los programas nuevos.\"}}" },
    "android": { "priority": "HIGH", "ttl": "86400s" }
  }
}
```

To test on one device, use `"token": "<FCM token>"` instead of `"topic"`, and add `"direct": true` to the payload.
Without it the test is a broadcast: it follows the window, the daily limit and the id check. The device cannot tell a
token send from a condition send by `from` (proven on a device on 2026-12-24), so the flag is the only signal.

A message with a `notification` block is shown by Android itself, without any of these rules. Do not use it for
announcements.

## Fields

| Field | Type | Rule on the device |
|---|---|---|
| `type` | string | Must be `announcement`. The app's FCM mapper uses it to hand the message to the module |
| `id` | string | Campaign id, `^[A-Za-z0-9_-]{1,40}$`. Sent to analytics as `campaign_id` and remembered once shown. Missing or invalid: nothing shows (`invalid_payload`) |
| `destination` | string | The screen a tap opens (`home`, `station`…). Kept as sent; the app decides what it opens. Missing or not a string: `home`. Unknown to the app: Home |
| `target_id` | string | Optional. The item inside the destination (a station or podcast id), `^[A-Za-z0-9_.:-]{1,100}$`. Invalid: dropped, the message stays valid (and opens the destination without a target) |
| `titles` | object | Language tag → title. Cut to 80 characters with `…` |
| `bodies` | object | Language tag → body. Cut to 240 characters with `…` |
| `audience` | object | Optional. The devices it is for ([Audience](#audience)). Missing: every device |
| `direct` | boolean | Required on every send to one token, never on a send to many devices. Only the JSON boolean `true` counts (not the string `"true"`). Ignored when `audience` is set or when the message comes from a topic |

Rules for `titles` and `bodies`:

- Tags must match `^[A-Za-z]{2,3}([-_][A-Za-z0-9]{2,8})?$`. At most 20 tags are kept.
- Values that are not strings, or are blank, are dropped.
- Control characters, format characters (such as bidi overrides) and line or paragraph separators become spaces. The
  zero-width joiner inside emoji is kept.
- Texts are trimmed.

## Audience

```json
"audience": {"languages": ["es", "pt-BR"], "min_version_code": 12400000, "max_version_code": 12499999}
```

- `audience` is optional, and each of its three fields is optional. Unknown keys are ignored.
- `languages`: a list of tags with the same pattern as the `titles` keys. The device's **first** app language must
  match one of them. A tag with a region (`pt-BR`) matches only that tag. A tag without a region (`pt`) matches
  every region of the language.
- `min_version_code`, `max_version_code`: whole numbers above 0, both ends included, compared with the app's version
  code. A device whose version code cannot be read is outside any audience with a bound.
- A device that does not match shows nothing (`not_in_audience`).
- These make the whole message invalid (`invalid_payload`): `audience` that is not an object; `languages` that is
  empty, not a list, or has an invalid tag; a version code that is not a whole number above 0; `min_version_code`
  above `max_version_code`. A targeted message that cannot be read never reaches everyone.
- A message with an `audience` is always a broadcast, even with `direct: true`.

## Languages

`en` is required: it is the fallback. How the device picks the text (`AnnouncementText.pick`):

1. It takes the app languages in order of preference (on Android 13+ this includes the per-app language).
2. For each one it tries the same tag (`pt-PT`), then the same language (`ca-ES` takes `ca`; `pt` takes the first
   `pt-*`).
3. If nothing matches, it takes `en`.

Tags are compared without case, `-` and `_` are the same, and the old codes equal the new ones: `in` = `id`
(Indonesian), `iw` = `he` (Hebrew), `ji` = `yi` (Yiddish). So `id` text reaches a device that reports `in`.

The title and the body always come from the same tag. If no tag has both, nothing shows (`missing_text`).

## Size and lifetime

- Keep the whole message under FCM's 4 KB limit. Ten languages of short text is about 1.5 KB.
- A `ttl` of up to one day is fine. A broadcast that arrives outside 09:00–20:59 is dropped, not kept for later.
