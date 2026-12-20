# Security Policy

## Supported versions

| Version | Supported |
| --- | --- |
| 0.1.x | Yes |

## Reporting a vulnerability

Report it privately through GitHub's [private vulnerability reporting](https://github.com/aa-blinov/romagram/security/advisories/new), or through the contact method listed on the repository owner's profile.

Please include:

- what the problem is, and which file or hook is involved,
- how to reproduce it, including the Instagram build and Android version,
- the impact you expect.

You should get an acknowledgement within a few days. If the report is valid, a fix and a release follow; if it is not, you will be told why.

## What counts as a vulnerability

The security surface of this project is:

- **The Xposed hooks and settings storage inside the Instagram process**, including any path where a hook could leak data, bypass a toggle, or weaken the host app.
- **The download pipeline**, including URL validation, filename sanitization and the MediaStore write path.
- **The telemetry rewrite layer**, including any request that should be blocked but is sent to a remote host instead of the local sink.
- **The landing page and release pipeline**, including script injection, dependency compromise and release artifact tampering.

A bug that makes the module misbehave in a way a user can trigger is a bug, and is welcome as an issue. A bug that lets someone who should not have access reach data they should not see, exfiltrate telemetry, or execute code in the host app is a vulnerability and should be reported privately.

## What is not a vulnerability

- A known Instagram server-side re-encode limit or a feature that does not work on an unsupported Instagram version.
- A missing hardening that has no exploit path.
- A finding that depends on an already-compromised device or a modified APK from a third-party mirror.
- The expected Android warning for a self-signed debug certificate; see `docs/disclaimer.md`.
