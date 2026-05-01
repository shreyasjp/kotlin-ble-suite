# kotlin-ble-suite

![CI](https://github.com/shreyasjp/kotlin-ble-suite/actions/workflows/ci.yml/badge.svg)

Kotlin BLE library for Android — serialized GATT client with suspend APIs.

> Pre-1.0. APIs are unstable. No releases yet.

## What this is

A Kotlin-first BLE library for Android with two goals:

- A serialized GATT client. Every operation goes through a single command queue with a mutex, so concurrent writes and notifications don't step on each other.
- Suspend APIs over `BluetoothGatt` callbacks, with Flows for notifications. Sequential device flows compose linearly instead of as nested callbacks.

## Modules

- `gatt-client` — serialized GATT client with suspend APIs. *In progress.*
- `command-response-engine` — request/response correlation on top of `gatt-client`. *Planned for 0.1.0.*
- `core` — shared types, logging, utilities.
- `app` — demo app dogfooding the library.

## Roadmap

- **0.1.0** — `gatt-client` + `command-response-engine`, JitPack publish, demo app.
- **0.2.0+** — Custom BLE Mesh utilities (DualServiceBearer, ProxyConnector).
- **Post-1.0** — Stabilization, scan/advertise helpers as they're needed.

## Install

Not yet published. Coming with 0.1.0.

## Build from source

```bash
git clone git@github.com:shreyasjp/android-ble-suite.git
cd android-ble-suite
./gradlew build
./gradlew test
```

## License

[Apache 2.0](LICENSE)

## Contact

Issues welcome on GitHub. For any other questions: [Email Me](mailto:shreyasjayaprakashcr7@gmail.com).
